# Delivery NDR Rescue

An automated delivery recovery system designed to help logistics teams reduce Return to Origin (RTO) by engaging customers after a failed delivery attempt.

- Live demo: https://delivery-ndr-rescue-omoj.onrender.com (free hosting: first load may take about a minute)
- Repository: https://github.com/nirmalassekar/delivery-ndr-rescue
- Design: [ARCHITECTURE.md](ARCHITECTURE.md)

## About the Project

Delivery NDR Rescue helps recover failed delivery attempts through a multilingual customer conversation workflow integrated with a Transport Management System (TMS).

The system helps identify delivery issues, collect customer responses, validate delivery information, and request suitable delivery actions.

## Key Features

- Multilingual customer conversations: English, Hindi, Hinglish and Tamil.
- Handles common Non-Delivery Report (NDR) reasons.
- Customer address collection and pincode serviceability validation.
- Delivery rescheduling with available time slots.
- Cash on Delivery (COD) to prepaid conversion.
- Return to Origin (RTO) confirmation.
- Customer opt-out handling.
- TMS integration for shipment updates.
- Evaluation workflow for testing customer conversations.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Backend programming |
| Spring Boot | Backend application |
| Spring Data JPA | Database interaction |
| MySQL 8.4 | Database |
| Maven | Build management |
| REST APIs | Application and TMS communication |
| HTML, CSS, JavaScript | Chat and dashboard interface |

## Project Workflow

1. Fetch failed delivery information.
2. Identify the NDR reason.
3. Start a customer conversation.
4. Understand the customer's response.
5. Validate address and delivery information when required.
6. Request rescheduling, prepaid conversion, or RTO through TMS.
7. Record the outcome.

## Project Structure

```
delivery-ndr-rescue/
├── src/
│   ├── main/
│   │   ├── java/
│   │   └── resources/
│   └── test/
├── ARCHITECTURE.md
├── .env.example
├── pom.xml
├── mvnw
└── README.md
```

## Local Setup

Prerequisites: Java 17, MySQL 8.4, Maven, Git.

```bash
git clone https://github.com/nirmalassekar/delivery-ndr-rescue.git
cd delivery-ndr-rescue
export DB_PASSWORD=your_mysql_password
export TMS_BASE_URL=your_tms_url
export TMS_API_KEY=your_tms_key
./mvnw spring-boot:run
```

Create the MySQL database and user first. Then open http://localhost:8080

## Environment Variables

See `.env.example`.

- `DB_URL`: JDBC URL (default: local MySQL)
- `DB_USERNAME`: database user (default: `ndr_app`)
- `DB_PASSWORD`: database password (required)
- `TMS_BASE_URL`: TMS sandbox URL (required)
- `TMS_API_KEY`: TMS sandbox key (required)
- `COST_PER_CONTACT_INR`: cost per contact (optional; the live value is assumed)

## Test Logins

No login required.

## Feature Status

- Checked on the live link: search, reminder, escalation, human takeover, agent reply, timeline, reschedule write to TMS.
- Checked by the evaluation script (action only): address update, prepaid, RTO, opt-out.
- The web chat uses the same recovery flow as the evaluation API.
- Known limits: replies are rule based (no LLM); starting a chat again reopens an escalated or taken-over conversation.

## Testing

Run `./mvnw test`

## Evaluation

With the app running: `python3 run_eval.py 300`

Latest run on all 300 samples: 263/279 passed (94.3%), 21 skipped.
It checks the action only, not the date, slot or address details.
Known gaps include some Tamil and Hindi address replies, Tamil prepaid requests and a Hinglish opt-out.

## AI Usage Log

- I used Claude as an assistant for parts of the coding, debugging, deployment steps, test scripts .
- I ran the commands, set up the Render deployment, tested the live app and ran the evaluation.