import { Counter, Rate, Trend } from 'k6/metrics';

export const eventsIngested = new Counter('iiq_events_ingested');
export const rateLimitedResponses = new Rate('iiq_rate_limited_rate');
export const endpointDuration = new Trend('iiq_endpoint_duration', true);

export function recordOutcome(res, eventCount = 1) {
  endpointDuration.add(res.timings.duration);
  rateLimitedResponses.add(res.status === 429 || res.status === 503);
  if (res.status >= 200 && res.status < 300) {
    eventsIngested.add(eventCount);
  }
}
