import http from 'k6/http';
import { check } from 'k6';

export const options = {
  vus: 50,
  duration: '60s',
};

export default function () {
  const url = 'http://localhost:8080/api/payments';
  const payload = JSON.stringify({
    merchantId: 'm-1',
    amountMinor: 100,
    currency: 'UAH',
    cardToken: `tok_slow_${__VU}_${__ITER}`,
  });

  const params = {
    headers: {
      'Content-Type': 'application/json',
    },
  };

  const res = http.post(url, payload, params);
  check(res, {
    'status is 201': (r) => r.status === 201,
  });
}
