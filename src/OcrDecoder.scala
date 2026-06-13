package ocr

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import java.util.Base64
import scala.util.matching.Regex
import scala.util.Try

import net.sourceforge.tess4j.{ITesseract, Tesseract}

/**
 * OCR decoding pipeline.
 *
 * This module contains the real OCR implementation I wrote to replace a
 * simulated ("dummy") decoder in a producer/consumer backpressure system.
 * The original system generated numbered image jobs and a downstream worker
 * was expected to decode them; the starter code only *simulated* decoding via
 * a hash function. My task was to make the decoding real while preserving the
 * existing output contract and runtime behaviour under load.
 *
 * The surrounding framework (the Pekko streaming pipeline, queueing,
 * backpressure metrics, and service topology) belonged to the assignment and
 * is intentionally NOT reproduced here. Only the OCR logic I authored is shown.
 */
object OcrDecoder {

  private val digitRegex: Regex = raw"\d+".r

  /** Configure a Tesseract instance restricted to digit recognition. */
  def createTesseract(): ITesseract = {
    val tess = new Tesseract()
    tess.setLanguage("eng")
    tess.setPageSegMode(7)                                   // treat image as a single text line
    tess.setVariable("tessedit_char_whitelist", "0123456789") // numbers only
    tess
  }

  /** Decode raw PNG bytes into a BufferedImage, failing loudly on invalid input. */
  def decodeImage(bytes: Array[Byte]): BufferedImage = {
    val image = ImageIO.read(new ByteArrayInputStream(bytes))
    if (image == null) throw new IllegalArgumentException("Invalid PNG")
    image
  }

  /** Run OCR on PNG bytes and return the recognized text (trimmed). */
  def runOcr(bytes: Array[Byte]): String = {
    val image = decodeImage(bytes)
    val tess = createTesseract()
    Option(tess.doOCR(image)).getOrElse("").trim
  }

  /** Extract the first integer found in the OCR text. */
  def extractNumber(text: String): Option[Int] =
    digitRegex.findFirstIn(text).flatMap(s => Try(s.toInt).toOption)

  /**
   * Heuristic confidence score based on how cleanly the recognized text
   * matches the extracted number. Exact match scores highest; a number found
   * inside noisier text scores lower.
   */
  def estimateConfidence(text: String, number: Int): Double = {
    val clean = text.replaceAll("\\s+", "")
    if (clean == number.toString) 0.95
    else if (clean.contains(number.toString)) 0.82
    else 0.65
  }

  /**
   * Full decode of a single base64-encoded PNG job.
   *
   * Returns a triple matching the existing decoder contract:
   *   (status, decodedNumber, confidence)
   *
   * On any failure (invalid image, OCR error, no digits found) it degrades
   * gracefully to a "failed" status with low confidence rather than throwing,
   * so the surrounding pipeline keeps running under load.
   */
  def decode(imagePngBase64: String): (String, Option[Int], Double) = {
    val bytes = Base64.getDecoder.decode(imagePngBase64)
    try {
      val text = runOcr(bytes)
      extractNumber(text) match {
        case Some(value) => ("decoded", Some(value), estimateConfidence(text, value))
        case None        => ("failed", None, 0.10)
      }
    } catch {
      case _: Throwable => ("failed", None, 0.05)
    }
  }
}
