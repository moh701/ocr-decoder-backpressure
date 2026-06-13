# OCR Decoder for a Backpressure System

This repository contains **my contribution** to a backend engineering assignment: a real OCR-based image decoder that I built to replace a simulated decoder inside a producer/consumer system demonstrating backpressure.

> **Scope note:** The original assignment included a larger starter system (a Pekko-based streaming pipeline, a control dashboard, queueing/metrics infrastructure, and Docker tooling) that was provided by the company and is **not** included here. This repository contains only the OCR decoding logic I authored, extracted into a standalone module so it can be read and reasoned about on its own.

## The problem (in my own words)

The system demonstrates **backpressure** between a fast producer and a slower consumer:

- A generator continuously produces numbered image jobs (a number rendered into a PNG).
- A downstream worker is supposed to decode each image back into its number.
- A bounded queue sits between them. When the producer outpaces the consumer, the queue fills, latency rises, and jobs start getting rejected.
- When load drops, the system should drain the backlog and recover.

The starter code never actually *read* the images — it faked decoding with a hash function. My job was to make the decoder real while keeping the existing behaviour (the output contract, the queue dynamics, the saturation/recovery behaviour) intact.

## What I built

A real OCR pipeline using **Tesseract** (via the Tess4J Java binding):

1. **Base64 → bytes** — decode the incoming PNG payload.
2. **Bytes → image** — read into a `BufferedImage`, failing loudly on invalid PNGs.
3. **OCR** — run Tesseract, configured for single-line, digits-only recognition (`tessedit_char_whitelist = 0123456789`) to maximise accuracy on the numeric workload.
4. **Extract** — pull the first integer out of the recognized text.
5. **Confidence** — assign a heuristic confidence score based on how cleanly the recognized text matches the extracted number.
6. **Graceful failure** — any error (invalid image, OCR failure, no digits) returns a `failed` status with low confidence instead of throwing, so the streaming pipeline keeps running under load.

The decoder returns the same `(status, decodedNumber, confidence)` shape the original contract expected, so no other service needed to change.

## Files

| File | Description |
|---|---|
| `src/OcrDecoder.scala` | The OCR pipeline I wrote (Tesseract config, image decode, OCR, number extraction, confidence). |
| `src/OcrDecoderSpec.scala` | Standalone tests for the pure extraction/confidence logic. |
| `build.sbt` | Dependency declaration for Tess4J. |

## Dependencies

- **Tess4J** (`net.sourceforge.tess4j:tess4j`) — Java wrapper around the Tesseract OCR engine.
- **Tesseract** native engine and the `eng` language data must be installed on the host (or inside the container) for the full OCR path to run.

## What I learned / trade-offs

- **OCR is not perfect.** Under real decoding, the system occasionally produces small recognition errors — which is exactly the point: it confirmed the decoder was doing real work rather than simulating. The confidence score reflects this uncertainty.
- **Graceful degradation matters under backpressure.** Throwing inside the streaming stage would have destabilised the queue dynamics, so every failure path returns a structured `failed` result instead.
- **Keep the contract stable.** By preserving the exact output shape, I avoided touching the generator, the dashboard, or the metrics layer — a deliberately bounded change.

## Validation

I validated the change by:

- building and running the test suite successfully,
- exercising the running system under low load (stable), high load (saturation, with rising queue depth and rejections), and recovery after reducing load,
- confirming decoded numbers matched expected values within OCR error margins.
