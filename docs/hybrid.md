# Hybrid inference design

Use GenieX GGUF backend for comparable CPU, GPU and Hexagon tests where supported; QAIRT compiled models are a separate NPU baseline. Do not assume QAIRT and GGUF KV layouts are interchangeable.

Session contract: load(model, device), prefill(tokens), export_cache(), import_cache(), decode(token), reset(), close(). Cache metadata must include model hash, layer count, head dimensions, dtype, layout, positions and RoPE configuration. Reject incompatible caches; never silently fall back.

Measure prefill tokens/s, decode tokens/s, time to first token, cache transfer latency, peak RSS, thermal state and sustained performance. Compare identical model weights, context, prompt token IDs and generation settings. Record SDK version, backend logs and actual device placement. Verify logits against reference within declared tolerance before measuring performance.

Hybrid acceptance: end-to-end TTFT improves over best single-device baseline including transfer; no cache corruption; no silent CPU fallback. If cross-runtime cache export is unavailable, investigate a shared GGML backend or retain single-device execution. Shared physical RAM does not imply zero-copy interoperability.

References: https://github.com/qualcomm/GenieX/blob/main/notes/run.md and https://github.com/qualcomm/GenieX/blob/main/docs/en/run/android/api-reference.mdx
