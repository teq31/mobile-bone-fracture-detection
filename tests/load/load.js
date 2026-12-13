// Load test: a fixed number of users analyse X-rays for a few minutes.
// k6 run -e BASE_URL=http://<server>:8080 -e VUS=5 -e DURATION=3m tests/load/load.js
import { analyze, setup } from './common.js';

export { setup };

export const options = {
    vus: Number(__ENV.VUS || 5),
    duration: __ENV.DURATION || '3m',
    summaryTrendStats: ['med', 'p(95)', 'max'],
    thresholds: {
        'http_req_duration{name:analysis}': ['p(95)<5000'],
        'http_req_failed{name:analysis}': ['rate<0.01'],
    },
};

export default function () {
    analyze();
}
