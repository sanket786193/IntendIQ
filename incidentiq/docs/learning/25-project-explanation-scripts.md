# 25 project explanation scripts

[Contents](README.md) · [26 resume description](26-resume-description.md) →

## 30 seconds

IncidentIQ is a portfolio application for teams investigating production errors. A service sends authenticated logs, rules group repeated failures into episodes, and responders manage an incident with evidence and a timeline. The backend uses Java, Spring Boot, PostgreSQL and Kafka. Optional AI suggests explanations that a human can inspect. The interesting design question is how to preserve work when a message or provider call fails.

## 60 seconds · recruiter

Imagine an on-call engineer receiving hundreds of messages about one recurring failure. IncidentIQ separates those observations from the case the team owns. Producers use service credentials while people use accounts and project roles. New logs and a record of work to publish are stored together. Background processing evaluates thresholds and groups related evidence. A responder can acknowledge a case, assign it, investigate and resolve it. The optional AI path uses stored evidence and relevant knowledge passages to suggest a hypothesis. It has no authority to repair infrastructure. This is a portfolio implementation. I can walk through the actual transaction boundaries and also show a known limitation in the event publisher that affects downstream automation.

## Three minutes · technical talk with source stops

**First minute.** Open LogIngestionController.ingestSingle. “The principal supplies the project and service. A client cannot establish ownership by putting an arbitrary project ID in a log. The chain for ingestion is separate from the human JWT chain. The use case checks quota, validates input and produces sanitized evidence. The insert result determines whether the response is 201 or duplicate success. Here is where the outbox intent is created.” Point to the inserted branch and ask what should survive rollback.

**Second minute.** Show OutboxPublishCoordinator and the claim SQL. “A poller claims a limited set of rows. It commits the claim before waiting on Kafka. Another worker can recover an expired claim. If the first worker resumes it cannot use an obsolete token to complete the new claim. Kafka may still have accepted the original message, so the detection consumer records a receipt with its local effect.” Draw the crash after acknowledgment. Explain why producer idempotence alone cannot cover this gap.

**Third minute.** Open DetectionEngineService and IncidentTransitionPolicy. “A rule revision and fingerprint identify a group. Late input can still contribute within the window. The episode groups repeated observations and the human response has a separate lifecycle. AI is a review aid. It assembles scoped evidence and checks references, but that cannot verify causation.” Finish by comparing the two publisher allowlists and describing the regression test in [F1](findings.md).

## Five minutes · architecture walkthrough

Use the three-minute talk as the middle. Add this first minute with the [architecture diagram](05-architecture-mastery.md). “All these workers belong to one Spring Boot application. HTTP and Kafka are adapters. Business operations depend on ports. A relational transaction is valuable where logs and publication intent must agree. A broker is useful where projection and detection need independent progress. Keeping one deployment reduces coordination overhead at the cost of shared failure and capacity.” Trace a port in both directions.

For the last minute show the [failure matrix](18-reliability-mastery.md). “A slow model should consume bounded worker capacity instead of holding an interactive transaction. An unavailable cache can increase database pressure. An accepted log can coexist with a failed publication, so HTTP latency alone is incomplete.” Point to readiness, failed outbox rows and an alert rule. State which evidence would be required for a live claim.

## Ten-minute demo · timed run sheet

|Minute|Action and narration|
|---|---|
|0–1|Identify branch, profile, synthetic project and known limitations. If runtime is unavailable label this a code walkthrough.|
|1–2|Show registration, role checks and a denied project request using fixtures.|
|2–3|Trace service creation and masked credential display. Keep real keys off-screen.|
|3–4|Compare a new and duplicate input. Show why only new data enqueues.|
|4–5|Draw PENDING to PROCESSING to PUBLISHED or FAILED. Show receipt uniqueness.|
|5–6|Dry-run chapter 12. Explain why one repeated error does not imply one new case.|
|6–7|Trace acknowledgment and resolution with an expected version. Show timeline and response cycle.|
|7–8|Show F1 and use a labeled fixture to explain manual investigation and bounded tools.|
|8–9|Compare keyword and vector results and explain one invalid citation.|
|9–10|Show a dashboard query, test evidence and the next verification gate. Do not claim fixture output as live delivery.|

## Detailed design interview

Use [22 system design interview](22-system-design-interview.md). Spend 3 minutes clarifying tenancy and loss, 4 estimating storage and recovery, 5 drawing contracts and state, 5 defending duplicate handling, 4 on retrieval and 4 on failure recovery and operational limits.

## Personal prompts

Adapt only what matches your own contribution. Motivation can be the gap between repeated alerts and an accountable human response. A difficult problem to discuss is the crash after broker acceptance. Explain the local transaction decision and its cost. For testing, name an assertion you personally inspected and distinguish tests written from tests executed. For reliability, show bounded workers and fenced updates. A rebuild could centralize topic policy. Next, verify the real lifecycle pipeline and measure retrieval relevance before tuning model choice.
