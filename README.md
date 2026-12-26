# Delivery NDR Rescue

Automated recovery of failed deliveries through a multilingual chat integrated with a TMS.

- Live demo: https://delivery-ndr-rescue-omoj.onrender.com (free hosting, first load may take a minute)
- Code: https://github.com/nirmalassekar/delivery-ndr-rescue
- Design: [ARCHITECTURE.md](ARCHITECTURE.md)

## Stack
Java 17, Spring Boot, Spring Data JPA, MySQL, Maven, HTML/CSS/JavaScript.

## Setup
1. Clone the repo and `cd delivery-ndr-rescue`.
2. Create a MySQL database and user.
3. Export the variables listed in `.env.example` with your own values.
4. Run `./mvnw spring-boot:run` and open http://localhost:8080

Tests: `./mvnw test`

## Test logins
No login required.

## Feature status
- Checked on the live link: search, reminder, escalation, human takeover, agent reply, timeline, reschedule write to TMS.
- Checked by the evaluation script (action only): address update, prepaid, RTO, opt-out.
- Known limits: the web chat screen gives generic replies and blocks replies after escalation. No LLM is used; replies are rule based.

## Evaluation
With the app running: `python3 run_eval.py 300`

263/279 passed (94.3%), 21 skipped. It checks the action only, not date, slot or address details.
Known gaps include some Tamil and Hindi address replies, Tamil prepaid requests and a Hinglish opt-out.

## Cost metric
`COST_PER_CONTACT_INR` is an assumed value.

## AI usage log
- I used Claude as an assistant for parts of the coding, debugging, deployment steps, test scripts and documentation.
- I ran the commands, set up the Render deployment, tested the live app and ran the evaluation.
