"""k6 --summary-export 결과를 단계(동시 사용자 수)×엔드포인트 표로 정리한다.

    python3 perf/summarize.py perf-results/summary.json
"""

import json
import re
import sys

PATTERN = re.compile(r"^http_req_duration\{stage:(\w+)(?:,name:(\w+))?\}$")


def main(path: str) -> None:
    metrics = json.load(open(path, encoding="utf-8"))["metrics"]
    rows = {}
    for key, value in metrics.items():
        m = PATTERN.match(key)
        if not m:
            continue
        stage, name = m.group(1), m.group(2) or "(전체)"
        if value.get("max", 0) == 0 and value.get("avg", 0) == 0:
            continue
        rows.setdefault(name, {})[stage] = value

    stages = sorted({s for r in rows.values() for s in r}, key=int)
    header = "| 엔드포인트 | " + " | ".join(f"{s}명 p50 / p95 (ms)" for s in stages) + " |"
    print(header)
    print("|" + " --- |" * (len(stages) + 1))
    order = ["(전체)"] + sorted(
        (n for n in rows if n != "(전체)"),
        key=lambda n: -max(rows[n].get(s, {}).get("p(95)", 0) for s in stages),
    )
    for name in order:
        cells = []
        for s in stages:
            v = rows[name].get(s)
            cells.append(f"{v['med']:.0f} / {v['p(95)']:.0f}" if v else "-")
        print(f"| {name} | " + " | ".join(cells) + " |")

    reqs = metrics.get("http_reqs", {})
    failed = metrics.get("http_req_failed", {})
    print()
    print(f"총 요청 {reqs.get('count', 0):.0f}건, 평균 {reqs.get('rate', 0):.1f} req/s, 실패율 {failed.get('value', 0) * 100:.2f}%")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "perf-results/summary.json")
