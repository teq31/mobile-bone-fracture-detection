import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

const USER = { name: 'Load Test', email: 'load-test@mail.com', password: 'loadtest123', role: 'PATIENT' };
const JSON_HEADERS = { headers: { 'Content-Type': 'application/json' } };

// demo/xrays/1-right-front.png saved with a grey palette
const XRAY = new Uint8Array(open('./xray.png', 'b'));
const PLTE = chunkStart(XRAY, 'PLTE');

const analyses = new Counter('analyses');
let token = null;

export function setup() {
    // 409 when the user already exists from an earlier run, that is fine
    http.post(`${BASE_URL}/api/auth/register`, JSON.stringify(USER),
        Object.assign({ responseCallback: http.expectedStatuses(201, 409) }, JSON_HEADERS));
}

export function analyze() {
    if (token === null) {
        token = login();
        if (token === null) {
            sleep(1); // try again a bit later, do not flood a server that is down
            return;
        }
    }
    const file = http.file(uniqueXray().buffer, 'xray.png', 'image/png');
    const res = http.post(`${BASE_URL}/api/analyses`, { image: file, bodyPart: 'WRIST' }, {
        headers: { Authorization: `Bearer ${token}` },
        tags: { name: 'analysis' },
        timeout: '120s',
    });
    const ok = check(res, {
        'analysis 201': (r) => r.status === 201,
        'fracture found': (r) => r.status === 201 && r.json('detections').some((d) => d.label === 'fracture'),
    });
    if (ok) {
        analyses.add(1);
    }
}

function login() {
    const res = http.post(`${BASE_URL}/api/auth/login`,
        JSON.stringify({ email: USER.email, password: USER.password }),
        Object.assign({ tags: { name: 'login' } }, JSON_HEADERS));
    check(res, { 'login 200': (r) => r.status === 200 });
    return res.status === 200 ? res.json('token') : null;
}

// The same X-ray would come from the cache (CachingAspect) and skip the model.
// Greys 96..127 of the palette become one level lighter or not, after a random number,
// so every upload is a slightly different image.
function uniqueXray() {
    const copy = XRAY.slice();
    const bits = Math.floor(Math.random() * 0x100000000);
    for (let i = 0; i < 32; i++) {
        if ((bits >>> i) & 1) {
            const entry = PLTE + 8 + (96 + i) * 3;
            copy[entry] += 1;
            copy[entry + 1] += 1;
            copy[entry + 2] += 1;
        }
    }
    const length = readInt(copy, PLTE);
    writeInt(copy, PLTE + 8 + length, crc32(copy, PLTE + 4, PLTE + 8 + length));
    return copy;
}

function chunkStart(png, type) {
    let i = 8;
    while (i < png.length) {
        const name = String.fromCharCode(png[i + 4], png[i + 5], png[i + 6], png[i + 7]);
        if (name === type) {
            return i;
        }
        i += 12 + readInt(png, i);
    }
    throw new Error(`no ${type} chunk in xray.png`);
}

function readInt(bytes, i) {
    return ((bytes[i] << 24) | (bytes[i + 1] << 16) | (bytes[i + 2] << 8) | bytes[i + 3]) >>> 0;
}

function writeInt(bytes, i, value) {
    bytes[i] = value >>> 24;
    bytes[i + 1] = (value >>> 16) & 0xff;
    bytes[i + 2] = (value >>> 8) & 0xff;
    bytes[i + 3] = value & 0xff;
}

function crc32(bytes, from, to) {
    let crc = 0xffffffff;
    for (let i = from; i < to; i++) {
        crc ^= bytes[i];
        for (let k = 0; k < 8; k++) {
            crc = (crc >>> 1) ^ (0xedb88320 & -(crc & 1));
        }
    }
    return (crc ^ 0xffffffff) >>> 0;
}
