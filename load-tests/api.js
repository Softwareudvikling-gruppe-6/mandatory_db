import http from "k6/http";
import { check } from "k6";

export const options = {
  scenarios: {
    load: { executor: "constant-vus", vus: 5, duration: "10s" },
    stress: {
      executor: "ramping-vus",
      startVUs: 0,
      stages: [{ duration: "15s", target: 15 }],
      startTime: "10s",
    },
    spike: {
      executor: "ramping-vus",
      startVUs: 0,
      stages: [
        { duration: "5s", target: 30 },
        { duration: "5s", target: 0 },
      ],
      startTime: "25s",
    },
  },
  thresholds: { http_req_failed: ["rate<0.05"] },
};

export default function () {
  const res = http.get("http://127.0.0.1:8080/health");
  check(res, { "health is 200": (r) => r.status === 200 });
}
