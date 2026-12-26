##Delivery NDR Rescue

An automated delivery recovery system designed to help logistics teams reduce Return to Origin (RTO) by engaging customers after a failed delivery attempt.

About the Project

Delivery NDR Rescue helps recover failed delivery attempts through a multilingual customer conversation workflow integrated with a Transport Management System (TMS).

The system helps identify delivery issues, collect customer responses, validate delivery information, and request suitable delivery actions.

Key Features

- Multilingual customer conversations.
- Supports English, Hindi, Hinglish, and Tamil.
- Handles common Non-Delivery Report (NDR) reasons.
- Customer address collection and pincode serviceability validation.
- Delivery rescheduling with available time slots.
- Cash on Delivery (COD) to prepaid conversion.
- Return to Origin (RTO) confirmation.
- Customer opt-out handling.
- TMS integration for shipment updates.
- Evaluation workflow for testing customer conversations.

Technology Stack

Technology| Purpose
Java 17| Backend programming
Spring Boot| Backend application
Spring Data JPA| Database interaction
MySQL 8.4| Database
Maven| Build management
REST APIs| Application and TMS communication
HTML, CSS, JavaScript| Dashboard interface

Project Workflow

1. Fetch failed delivery information.
2. Identify the NDR reason.
3. Start a customer conversation.
4. Understand the customer's response.
5. Validate address and delivery information when required.
6. Request rescheduling, prepaid conversion, or RTO through TMS.
7. Record the outcome.

Project Structure

delivery-ndr-rescue/
├── docs/
├── src/
│ ├── main/
│ │ ├── java/
│ │ └── resources/
│ └── test/
├── pom.xml
├── mvnw
└── README.md

Prerequisites

- Java 17
- MySQL 8.4
- Maven
- Git

Local Setup

1. Clone the repository:

git clone https://github.com/nirmalassekar/delivery-ndr-rescue.git

2. Open the project directory:

cd delivery-ndr-rescue

3. Configure the MySQL database and credentials in your environment.

4. Set the database password:

export DB_PASSWORD=your_mysql_password

5. Run the application:

./mvnw spring-boot:run

6. Open the application:

http://localhost:8080

Testing

Run the automated tests using:

./mvnw test

Repository

"GitHub - Delivery NDR Rescue" (https://github.com/nirmalassekar/delivery-ndr-rescue)

Live Demo

https://delivery-ndr-rescue-omoj.onrender.com (free hosting: first load may take about a minute)

Project Goal

To improve delivery recovery, reduce avoidable RTO, and provide a better customer experience through automated multilingual communication and TMS integration.

## Environment Variables

- `DB_URL`: JDBC URL (default: local MySQL)
- `DB_USERNAME`: database user (default: `ndr_app`)
- `DB_PASSWORD`: database password (required)
- `TMS_BASE_URL`: TMS sandbox URL (required)
- `TMS_API_KEY`: TMS sandbox key (required)
- `COST_PER_CONTACT_INR`: cost per contact (optional)

## Evaluation

With the app running: `python3 run_eval.py 300`

Latest run on all 300 samples: 263/279 passed (94.3%), 21 skipped.
It checks the action only, not the date, slot or address details.
Known gaps include some Tamil and Hindi address replies, Tamil prepaid requests and a Hinglish opt-out.

COST_PER_CONTACT_INR is an assumed value.
