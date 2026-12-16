# sllm — Snapdragon LLM laboratory

Android-first research project targeting Galaxy S25 / Snapdragon 8 Elite (SM8750). Goal: measure CPU, Adreno GPU, Hexagon NPU and experimental split prefill/decode inference.

## Initial runnable component
The host-side Python benchmark harness drives an Android llama-bench executable through ADB and saves raw JSON results. No root required for the CPU baseline. GPU/NPU require a compatible build and vendor runtime. This is not yet an Android APK or a hybrid inference implementation.

## Quick start
Install Python 3 and adb, enable USB debugging, and authorize your computer. Build llama.cpp for Android arm64 with the desired backend, then push llama-bench, required shared libraries and a small GGUF model to /data/local/tmp/sllm. Run:
```sh
python3 tools/bench.py --model /data/local/tmp/sllm/model.gguf --device none --layers 0 --output cpu.json
```
For GPU/NPU, inspect the executable's --list-devices and --help; use the actual backend device name and set --layers 99. A successful command alone does not establish hardware utilization.

## Roadmap
1. Reproducible CPU/GPU/NPU baseline on a 0.6–3B model.
2. Qualcomm GenieX/QAIRT integration and explicit device selection.
3. Native session interface with prefill, decode, KV export/import and cancellation.
4. Experimental NPU prefill to GPU decode, gated by cache compatibility and measured transfer costs.
5. .NET MAUI Blazor Android UI with streaming chat, metrics, thermal status and offline model management.

References: https://github.com/qualcomm/GenieX ; https://github.com/ggml-org/llama.cpp ; https://aihub.qualcomm.com/
