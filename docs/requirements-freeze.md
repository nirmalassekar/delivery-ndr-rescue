# Dellivery NDR Rescue
## Requirements Freeze – 21 December 2026

### 1. Project Objective
Build a chat-based NDR recovery system that reaches customers
within 30 minutes of a failed delivery attempt, helps resolve
delivery issues, and updates the TMS with the outcome.

### 2. Customer Language Support
Support these four languages:
- English
- Hindi
- Hinglish (Roman script)
- Tamil

### 3. NDR Failure Reasons
Handle these five NDR failure reasons:
- CUSTOMER_NOT_REACHABLE
- ADDRESS_ISSUE
- COD_NOT_READY
- CUSTOMER_REFUSED
- FUTURE_DELIVERY_REQUESTED

### 4. Customer Interaction
- Chat-based customer conversations.
- Understand customer responses and identify the outcome.
- Send only one reminder when the customer does not reply.
- Escalate no-reply conversations to the NDR operations team.
- End abusive conversations politely.
- If the customer says STOP, call the opt-out endpoint.
- Never message an opted-out customer again.

### 5. Delivery Recovery
- Collect corrected address details: house number, landmark and pincode.
- Validate pincode serviceability before updating an address.
- Allow reattempt scheduling from today up to 3 days ahead.
- Do not allow Sunday reattempts.
- Support morning, afternoon and evening slots.
- Convert COD shipments to prepaid using the TMS flow.
- Do not promise refunds, discounts or free delivery.
- Confirm RTO when the customer insists they did not order.

### 6. TMS Integration
- Create a sandbox tenant and use its API key.
- Fetch NDR events using pagination (50 records per page).
- Fetch shipment details.
- Reschedule delivery.
- Update delivery address.
- Convert payment mode to prepaid.
- Confirm RTO.
- Handle customer opt-out.
- Validate pincode serviceability.
- Write recovery outcomes into the TMS.

### 7. API Reliability and Safety
- Use Bearer token authentication.
- Respect the limit of 30 requests per minute per key.
- Retry HTTP 429 using Retry-After.
- Retry temporary HTTP 5xx failures.
- Use Idempotency-Key for write requests.
- Prevent duplicate reattempt bookings.
- Poll the NDR feed because the webhook may drop events.
- Never send customer phone numbers or addresses to third-party AI logs.

### 8. Operations Dashboard
- Show NDR and conversation details.
- Allow the operations team to search and filter.
- Show conversation history.
- Allow human takeover of conversations.
- Show rescued shipment counts.
- Track operational metrics, including cost per rescued shipment.

### 9. Testing
- Integrate with 2,000 sandbox NDR events.
- Evaluate against 300 sample conversations and their gold outcomes.
- Test all four supported languages.
- Test no-reply, STOP, abusive responses and recovery outcomes.
- Test pagination, rate limits, retries and duplicate-write prevention.

### 10. Success Metrics
Pilot targets from the client brief:
- Reduce RTO rate from 31% to below 24%.
- Achieve reattempt success above 70%.
- Keep median resolution time under 2 hours.
- Track cost per rescued shipment; the client target is INR 10 or less.

### 11. Technology
- Java 17
- Spring Boot
- MySQL
- Provided TMS sandbox API
- GitHub

### 12. Scope Freeze
The requirements above define the pilot scope.
Any additional features will be treated as enhancements.
