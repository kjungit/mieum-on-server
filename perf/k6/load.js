// 앱 사용 흐름을 흉내 내는 부하 테스트. 실행 방법과 시나리오 설명은 perf/README.md 참고.
//
//   k6 run perf/k6/load.js                       # 기본: 동시 사용자 50 → 100 → 200명
//   k6 run -e PROFILE=smoke perf/k6/load.js      # 1명이 30초 동안 흐름이 끝까지 도는지 확인
//   k6 run -e PROFILE=stress perf/k6/load.js     # 400 → 800 → 1200명, 한계 확인
import http from "k6/http";
import exec from "k6/execution";
import { check, sleep } from "k6";
import { Counter } from "k6/metrics";

const BASE = __ENV.BASE_URL || "http://localhost:18080";
const PASSWORD = "Perf1234!";
const USER_COUNT = 10000;
const PROFILE = __ENV.PROFILE || "load";

// 시드 데이터의 제품 이름은 "브랜드 + 맛 + 종류"다. 사용자는 짧은 단어로 검색한다고 보고 섞었다.
const KEYWORDS = [
  "사과", "바나나", "고구마", "단호박", "한우", "치즈", "요거트", "망고",
  "쌀과자", "떡뻥", "퍼프", "젤리", "주스", "소고기죽", "쌀미음", "과일퓨레",
  "미음베베", "아기곰", "새싹", "꼬마", "베", "죽",
];
const CATEGORIES = ["이유식", "간식", "음료", "유제품", "퓨레", "반찬"];

// 단계별 동시 사용자 수. 회원 1만 명 중 하루 30%가 쓰고 그중 5~7%가 같은 순간에 앱을 보고 있다고
// 가정하면 평시 약 150~200명이다. 50·100명은 비교 기준선이다.
// stress는 한계를 찾는 용도다 — 어디서 응답이 무너지는지 본다.
const STAGES =
  PROFILE === "stress"
    ? [
        { label: "400", ramp: "30s", hold: "1m", target: 400 },
        { label: "800", ramp: "30s", hold: "1m", target: 800 },
        { label: "1200", ramp: "30s", hold: "1m", target: 1200 },
      ]
    : [
        { label: "50", ramp: "30s", hold: "2m", target: 50 },
        { label: "100", ramp: "30s", hold: "2m", target: 100 },
        { label: "200", ramp: "30s", hold: "2m", target: 200 },
      ];

function toSeconds(s) {
  return s.endsWith("m") ? parseInt(s, 10) * 60 : parseInt(s, 10);
}

// 측정은 각 단계의 유지 구간만 집계한다(램프 구간은 "ramp"로 따로 태깅).
function currentStage() {
  let t = exec.instance.currentTestRunDuration / 1000;
  for (const s of STAGES) {
    const ramp = toSeconds(s.ramp);
    const hold = toSeconds(s.hold);
    if (t < ramp) return "ramp";
    t -= ramp;
    if (t < hold) return s.label;
    t -= hold;
  }
  return "ramp";
}

const thresholds = {
  http_req_failed: ["rate<0.01"],
  unexpected_status: ["count<1"],
};
const ENDPOINTS = [
  "login", "me", "children", "categories", "recent_list", "search", "search_category",
  "product_detail", "analysis", "recent_put", "alternatives", "compare", "favorites",
  "favorite_add", "favorite_remove", "scans", "scan_analysis",
];
for (const s of STAGES) {
  thresholds[`http_req_duration{stage:${s.label}}`] = ["p(95)<800"];
  for (const e of ENDPOINTS) {
    // 엔드포인트×단계별 지표를 요약에 남기기 위한 항목이다(합격 기준이 아니라 집계용).
    thresholds[`http_req_duration{stage:${s.label},name:${e}}`] = ["max>=0"];
  }
}

export const options =
  PROFILE === "smoke"
    ? { vus: 1, duration: "30s", thresholds: { http_req_failed: ["rate<0.01"], unexpected_status: ["count<1"] } }
    : {
        scenarios: {
          browse: {
            executor: "ramping-vus",
            startVUs: 0,
            stages: [
              ...STAGES.flatMap((s) => [
                { duration: s.ramp, target: s.target },
                { duration: s.hold, target: s.target },
              ]),
              { duration: "20s", target: 0 },
            ],
            gracefulRampDown: "10s",
          },
        },
        thresholds,
        summaryTrendStats: ["avg", "med", "p(90)", "p(95)", "p(99)", "max"],
      };

const unexpectedStatus = new Counter("unexpected_status");

let token = null;
let userNo = null;

function pick(arr) {
  return arr[Math.floor(Math.random() * arr.length)];
}

function think() {
  sleep(1 + Math.random() * 2);
}

function params(name) {
  return {
    headers: token ? { Authorization: `Bearer ${token}`, "Content-Type": "application/json" } : { "Content-Type": "application/json" },
    tags: { name, stage: currentStage() },
  };
}

function call(method, path, name, body = null, okStatuses = [200]) {
  const res = http.request(method, `${BASE}${path}`, body, params(name));
  const ok = check(res, { [`${name} ${okStatuses.join("/")}`]: (r) => okStatuses.includes(r.status) });
  if (!ok) {
    unexpectedStatus.add(1, { name });
    if (__ENV.DEBUG) console.warn(`${name} ${res.status} ${String(res.body).slice(0, 200)}`);
  }
  if (res.status === 401 && name !== "login") token = null;
  return res;
}

function data(res) {
  try {
    return res.json("data");
  } catch (e) {
    return null;
  }
}

// 목록 응답은 배열이거나, slice 페이징(PR #42) 이후에는 {items, hasNext}다. 둘 다 받는다.
function list(res) {
  const d = data(res);
  if (Array.isArray(d)) return d;
  return (d && d.items) || [];
}

function login() {
  // 탈퇴 회원(50의 배수)은 건너뛰고, VU마다 다른 회원으로 로그인한다.
  if (userNo === null) {
    userNo = ((exec.vu.idInTest * 37) % USER_COUNT) + 1;
    if (userNo % 50 === 0) userNo += 1;
  }
  const res = call("POST", "/api/auth/login", "login", JSON.stringify({ email: `perf${userNo}@mieumon.test`, password: PASSWORD }));
  token = res.status === 200 ? res.json("data.accessToken") : null;
}

export default function () {
  if (!token) {
    login();
    if (!token) {
      think();
      return;
    }
  }

  // 앱 진입 → 홈
  call("GET", "/api/users/me", "me");
  const children = data(call("GET", "/api/children", "children")) || [];
  const child = children.length ? pick(children) : null;
  call("GET", "/api/products/categories", "categories");
  call("GET", "/api/recent-views", "recent_list");
  think();

  // 검색 (20%는 카테고리 탭으로 탐색)
  const searchRes =
    Math.random() < 0.2
      ? call("GET", `/api/products?category=${encodeURIComponent(pick(CATEGORIES))}`, "search_category")
      : call("GET", `/api/products?keyword=${encodeURIComponent(pick(KEYWORDS))}`, "search");
  const products = list(searchRes);
  think();

  if (products.length && child) {
    // 상위 20개 안에서 고른다 — 사람은 목록 앞쪽을 누른다.
    const product = pick(products.slice(0, 20));
    call("GET", `/api/products/${product.id}`, "product_detail");
    call("GET", `/api/analysis?childId=${child.id}&productId=${product.id}`, "analysis");
    call("PUT", `/api/recent-views/${product.id}`, "recent_put");
    think();

    if (Math.random() < 0.3) {
      call("GET", `/api/analysis/alternatives?childId=${child.id}&productId=${product.id}`, "alternatives");
      think();
    }
    if (Math.random() < 0.2 && products.length >= 3) {
      const ids = products.slice(0, 20).sort(() => Math.random() - 0.5).slice(0, 3).map((p) => p.id);
      call("GET", `/api/analysis/compare?childId=${child.id}&productIds=${ids.join(",")}`, "compare");
      think();
    }
    if (Math.random() < 0.1) {
      call("POST", `/api/favorites/${product.id}`, "favorite_add", null, [200, 201, 409]);
      call("DELETE", `/api/favorites/${product.id}`, "favorite_remove", null, [200, 204, 404]);
    }
  }

  if (Math.random() < 0.3) {
    call("GET", "/api/favorites", "favorites");
    think();
  }

  if (Math.random() < 0.2 && child) {
    const scans = list(call("GET", "/api/ocr/scans", "scans"));
    if (scans.length) {
      call("GET", `/api/analysis/scans/${pick(scans).id}?childId=${child.id}`, "scan_analysis");
    }
    think();
  }
}
