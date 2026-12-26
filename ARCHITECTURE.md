# Architecture

```mermaid
flowchart LR
  TMS[TMS sandbox] -->|polling open NDRs| APP[Spring Boot app]
  APP <--> DB[(MySQL database)]
  APP <--> CHAT[Web chat]
  APP -->|reattempt, address, prepaid, RTO, opt-out| TMS
  APP <--> OPS[Ops dashboard]
```

## Data model (linked by ndrId)

- NdrEvent: AWB, brand, reason, attempt, payment mode, COD amount
- NdrConversation: language, status, reminder, opt-out, escalation
- NdrChatMessage: message, sender, time
- TimelineEvent: type, detail, time

## Trade-offs

- Keyword rules instead of an LLM: predictable, but misses some phrasings.
- Polling instead of webhooks.
- TMS calls are spaced 2.1 s apart and retried on 429 and 5xx.
- No login on the dashboard: easy to demo, not safe for production.
