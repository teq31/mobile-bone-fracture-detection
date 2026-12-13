// Stress test: more and more users until the times or the errors go wrong.
// Only on our own server, announced on the group first.
// k6 run -e BASE_URL=http://<server>:8080 tests/load/stress.js
import { analyze, setup } from './common.js';

export { setup };

export const options = {
    stages: [
        { duration: '1m', target: 10 },
        { duration: '1m', target: 20 },
        { duration: '1m', target: 40 },
        { duration: '1m', target: 60 },
        { duration: '1m', target: 80 },
        { duration: '30s', target: 0 },
    ],
    summaryTrendStats: ['med', 'p(95)', 'max'],
};

export default function () {
    analyze();
}
