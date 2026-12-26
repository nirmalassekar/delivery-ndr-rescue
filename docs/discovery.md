# Discovery note: Dellivery NDR Rescue

## Users
- NDR desk in Gurugram (40 people): monitors chats and takes over when needed.
- Customers whose delivery failed: reply in English, Hinglish, Hindi or Tamil.
- Head of Last-Mile Operations: tracks RTO rate and re-attempt success.

## Today's process
- About 18% of COD shipments fail on the first attempt.
- The desk calls from a spreadsheet and reaches about 35% of customers, usually after the return is already marked.
- Each RTO costs the brand INR 150 to 200.

## Success metrics (4 weeks)
- RTO rate on pilot brands: 31% to below 24%.
- Re-attempt success: above 70%.
- Median time to resolve: under 2 hours.

## In scope
- Chat for NDR cases: new slot, corrected address, online payment, confirmed return.
- Write the outcome to the TMS; STOP opt-out; desk takeover.

## Not in scope (this build)
- Outbound voice calls, real WhatsApp or SMS delivery.
- Free-form language understanding: replies are matched with rules and keywords.
- Refunds, discounts or free delivery.

## Known limits
- Conversation state is in memory; a restart needs a new conversation.
- Reminders are simulated, not sent.

## Risks
- Rules can misread unusual wording. Mitigation: confirm before every write, desk takeover.
- TMS may lose a successful response. Mitigation: the same idempotency key per shipment and action.
- TMS rate limit and slowness. Mitigation: retry with backoff and Retry-After.
