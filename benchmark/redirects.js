import http from 'k6/http';
import { check } from 'k6';
import { SharedArray } from 'k6/data';

const BASE = __ENV.BASE_URL || 'http://app:8080';
const RATE = Number(__ENV.RATE || 300);           // target requests per second
const DURATION = __ENV.DURATION || '60s';
const MAXVUS = Number(__ENV.MAXVUS || 1000);
const WARMUP = __ENV.WARMUP || '30s';

// Loaded once and shared by all virtual users.
const codes = new SharedArray('codes', () => open('/bench/codes.txt').split('\n').filter(Boolean));

// A 302 is the EXPECTED answer here; anything else (404, 429, 500) counts as a failure.
http.setResponseCallback(http.expectedStatuses(302));

export const options = {
    discardResponseBodies: true,
    summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
    scenarios: {
        warmup: {
            executor: 'ramping-arrival-rate',          // ramps up instead of hitting a cold JVM at full speed
            exec: 'redirect',
            startRate: 50, timeUnit: '1s',
            stages: [{ target: RATE, duration: WARMUP }],
            preAllocatedVUs: 100, maxVUs: MAXVUS,
        },
        measure: {
            executor: 'constant-arrival-rate',
            exec: 'redirect',
            startTime: WARMUP,
            rate: RATE, timeUnit: '1s', duration: DURATION,
            preAllocatedVUs: 200, maxVUs: MAXVUS,
        },
    },
    thresholds: {
        // A run is only valid if the measure window dropped nothing and failed (almost) nothing.
        'dropped_iterations{scenario:measure}': [`count<=${Math.floor(RATE * 0.06)}`],   // 0.1% of RATE x 60 s
        'http_req_failed{scenario:measure}': ['rate<0.001'],
        // These always pass; they make k6 print the measure-phase numbers on their own lines.
        'http_req_duration{scenario:measure}': ['max>=0'],
        'http_reqs{scenario:measure}': ['count>=0'],
    },
};

export function redirect() {
    const skew = Math.pow(Math.random(), 3);
    const code = codes[Math.floor(skew * codes.length)];
    http.get(`${BASE}/${code}`, { redirects: 0 });   // failures are counted by http_req_failed
}
