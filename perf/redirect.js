// k6 redirect workload (NFR-05, H-10; requirements §7): 50 VUs, 100 pre-created links,
// 15 s warm-up, then a separate 60 s measurement scenario. Closed model, no think time, redirects
// not followed. Targets (p95 <= 100 ms, >= 99.9% 302) are reported, not release gates.
// Run with scripts/perf.sh, which seeds the links k600000..k600099 first.
import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.BASE || 'http://host.docker.internal:8080';
const CODES = Array.from({ length: 100 }, (_, i) => `k60${String(i).padStart(4, '0')}`);

export const options = {
  scenarios: {
    warmup: { executor: 'constant-vus', vus: 50, duration: '15s', tags: { phase: 'warmup' } },
    measure: {
      executor: 'constant-vus', vus: 50, duration: '60s', startTime: '15s',
      tags: { phase: 'measure' },
    },
  },
  thresholds: {
    'http_req_duration{phase:measure}': ['p(95)<=100'],
    'checks{phase:measure}': ['rate>=0.999'],
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

export default function () {
  const code = CODES[Math.floor(Math.random() * CODES.length)];
  const res = http.get(`${BASE}/r/${code}`, { redirects: 0 });
  check(res, { 'status is 302': (r) => r.status === 302 });
}
