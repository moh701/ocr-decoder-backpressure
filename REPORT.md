# Assignment Report

## System Understanding

The system demonstrates back-pressure between a workload generator and a decoder worker.

When the generator produces jobs faster than the decoder can process them:

- queue depth increases
- latency increases
- some requests are rejected
- the system recovers when the load decreases

## What I Implemented

I replaced the dummy decoder with a real OCR-based implementation using Tesseract (via Tess4J).

The pipeline:

- decode base64 image
- convert to image format
- run OCR
- extract numeric value
- return result using the existing contract

## Validation

- build successful
- tests passed
- system tested under:
  - normal load
  - saturation scenario
  - recovery after reducing load

## Observation

OCR is not perfect and sometimes produces small errors. This confirms that the decoder is now performing real processing instead of simulation.

## Conclusion

The system behavior is preserved, and the decoder now uses a real OCR-based implementation while maintaining compatibility with the existing pipeline.
