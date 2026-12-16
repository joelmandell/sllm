"""Run llama-bench on an authorized Android device; preserve raw results."""
import argparse
import json
import shlex
import subprocess
from pathlib import Path

def adb(serial, *args):
    return subprocess.run(["adb", *(["-s", serial] if serial else []), *args],
                          check=True, capture_output=True, text=True).stdout

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--serial")
    p.add_argument("--binary", default="/data/local/tmp/sllm/llama-bench")
    p.add_argument("--model", required=True)
    p.add_argument("--device", required=True)
    p.add_argument("--layers", type=int, required=True)
    p.add_argument("--output", required=True, type=Path)
    p.add_argument("--repetitions", type=int, default=5)
    a = p.parse_args()
    if a.layers < 0 or a.repetitions < 1:
        p.error("invalid layers or repetitions")
    directory = str(Path(a.binary).parent)
    args = [a.binary, "-m", a.model, "--device", a.device, "-ngl", str(a.layers),
            "-p", "128,512,1024", "-n", "128", "-r", str(a.repetitions), "-o", "json"]
    command = "export LD_LIBRARY_PATH=" + shlex.quote(directory) + "; " + shlex.join(args)
    raw = adb(a.serial, "shell", command)
    results = json.loads(raw)
    if not isinstance(results, list) or not results:
        raise ValueError("No benchmark rows returned")
    report = {"requested_device": a.device, "requested_gpu_layers": a.layers,
              "hardware_verified": False, "command": args,
              "device_model": adb(a.serial, "shell", "getprop ro.product.model").strip(),
              "results": results}
    a.output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")

if __name__ == "__main__":
    main()
