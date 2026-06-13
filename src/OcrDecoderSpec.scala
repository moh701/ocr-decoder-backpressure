package ocr

/**
 * Minimal standalone tests for the OCR extraction and confidence logic.
 *
 * These exercise the pure functions (extractNumber, estimateConfidence) that
 * do not require a Tesseract installation, so they run anywhere. The full
 * end-to-end OCR path (runOcr) was validated inside the original system under
 * low-load, saturation, and recovery scenarios.
 *
 * Run with a Scala test runner of your choice (e.g. munit, scalatest), or
 * adapt these assertions into your framework.
 */
object OcrDecoderSpec {

  def main(args: Array[String]): Unit = {
    var passed = 0
    var failed = 0

    def check(name: String, cond: Boolean): Unit = {
      if (cond) { println(s"PASS: $name"); passed += 1 }
      else { println(s"FAIL: $name"); failed += 1 }
    }

    // extractNumber
    check("extracts a clean number", OcrDecoder.extractNumber("42") == Some(42))
    check("extracts number from noisy text", OcrDecoder.extractNumber("x 1234 y") == Some(1234))
    check("returns None when no digits", OcrDecoder.extractNumber("no digits") == None)
    check("extracts first number when multiple", OcrDecoder.extractNumber("12 34") == Some(12))

    // estimateConfidence
    check("exact match -> high confidence", OcrDecoder.estimateConfidence("42", 42) == 0.95)
    check("contained match -> medium confidence", OcrDecoder.estimateConfidence("a42b", 42) == 0.82)
    check("no match -> low confidence", OcrDecoder.estimateConfidence("99", 42) == 0.65)

    println(s"\n$passed passed, $failed failed")
    if (failed > 0) sys.exit(1)
  }
}
