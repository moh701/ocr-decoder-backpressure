name := "ocr-decoder"
version := "1.0.0"
scalaVersion := "3.3.1"

// Tess4J: Java wrapper around the Tesseract OCR engine.
// The native Tesseract engine and `eng` language data must also be installed
// on the host or container for the full OCR path to run.
libraryDependencies += "net.sourceforge.tess4j" % "tess4j" % "5.11.0"
