# TMS Integration Status

## Implemented
- Fetch NDR records using GET /v1/ndr.
- Fetch shipment details using GET /v1/shipments/{awb}.
- Bearer token authentication.
- HTTP 429 Retry-After handling.
- Temporary server error retry handling.

## Pending – TMS API Documentation Required
- Update delivery address.
- Reschedule delivery.
- Convert COD to prepaid.
- Confirm RTO.
- Customer opt-out update.
- Write NDR outcome.
- Pincode serviceability validation.
- Idempotency-Key support for write operations.
- Duplicate reschedule prevention.

## Limitation
The TMS write operations and serviceability validation cannot be safely implemented until the official TMS API endpoint specifications, request payloads, and response formats are available.

No undocumented TMS endpoints or payloads are assumed.
