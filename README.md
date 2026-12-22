# Career Copilot backend

A multi-agent job-search assistant, in **Spring Boot 4 (Java 21)** with **LangChain4j**. It serves the Career Copilot React frontend.

An orchestrator routes each chat message to one of four agents:

| Agent | What it does | Gated action |
| --- | --- | --- |
| Resume | Reads your resume and a job description, scores the match, rewrites bullets | none |
| Interview | Runs a mock interview; an independent "judge" model scores each answer | none |
| Apply | Reads a posting, writes the cover letter and screening answers | submitting needs your approval |
| LinkedIn | Turns what you learned into a post plus a short PDF, with guardrails | posting needs your approval |

The LLM never gets a "submit" or "publish" tool. It can only *prepare* an action and show an approval card; the action runs after you click Approve.

## Run it

Requirements: JDK 21. Maven comes with the project (`mvnw`).

```bash
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run
```

The API is on http://localhost:8000. Check it with `curl localhost:8000/actuator/health`.

With no settings it runs in **stub mode**: no LLM and no API key; scripted agents use the real services (storage, PDF, guardrails, approvals), and demo data is seeded. Point the frontend at it with `VITE_API_BASE_URL=http://localhost:8000` and `VITE_USE_MOCK=false`.

To use a real model, set two environment variables first:

| Provider | Settings |
| --- | --- |
| Gemini (free tier in Google AI Studio) | `AI_PROVIDER=gemini`, `GEMINI_API_KEY=...` |
| Anthropic | `AI_PROVIDER=anthropic`, `ANTHROPIC_API_KEY=...` |
| Amazon Bedrock | `AI_PROVIDER=bedrock`, `AI_MODEL=<model or inference profile id>`, AWS credentials |

`AI_MODEL` overrides the default model (`gemini-2.5-flash`, `claude-sonnet-5-5`).

## Configuration

All settings are in `src/main/resources/application.yml` and can be set as environment variables.

| Variable | Default | Meaning |
| --- | --- | --- |
| `PORT` | `8000` | HTTP port |
| `AI_PROVIDER` | `stub` | `stub`, `gemini`, `anthropic` or `bedrock` |
| `STORAGE_TYPE` | `memory` | `memory` (lost on restart) or `dynamodb` |
| `FILE_STORAGE` | `local` | `local` (`./data/uploads`) or `s3` |
| `SECURITY_ENABLED` | `false` | `true` requires a Cognito JWT on every request |
| `CORS_ORIGINS` | `http://localhost:5173,...` | origins allowed to call the API |
| `SEED_DEMO_DATA` | `true` | demo applications and interviews for the local user |
| `LINKEDIN_ACCESS_TOKEN` | empty | empty: you post the approved text yourself |

Profiles: `aws` (DynamoDB, S3, Cognito; see [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)) and `local-aws` (the same code against LocalStack: `docker compose up localstack`, then run with `SPRING_PROFILES_ACTIVE=local-aws`).

## API

JSON uses snake_case (`created_at`, `match_score`). Errors are `{"detail": "..."}`.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/sessions` | New chat `{title?}` |
| GET | `/sessions` | Chats, newest first |
| GET / PATCH / DELETE | `/sessions/{id}` | One chat with messages / rename / delete |
| POST | `/sessions/{id}/messages` | Send `{text, attachment_ids}`; the answer streams back as Server-Sent Events |
| POST | `/approvals/{id}` | `{decision: "approve" or "reject", edits?}`; optional `Idempotency-Key` header |
| GET | `/approvals/{id}` | The approval card |
| POST | `/uploads` | Multipart: `file`, `kind` (`resume`, `jd`, ...), `session_id?` |
| GET | `/uploads/{id}`, `/uploads/{id}/content` | Metadata, file |
| GET | `/applications[?status=]` | Tracked applications |
| GET / PATCH | `/applications/{id}` | One application / move its status `{status}` |
| GET | `/interview/sessions[/{id}]` | Mock interview results |
| GET | `/actuator/health` | Health check |

### Chat stream

`POST /sessions/{id}/messages` answers with `text/event-stream`. Every event's data has `id`, `invocation_id`, `author`, `timestamp` and `type`, plus:

| Event | Payload |
| --- | --- |
| `agent_routed` | `agent`, `reason` |
| `tool_call` | `tool_call_id`, `name`, `args`, `status` (`running`, `success`, `error`), `result` |
| `token` | `text` (a piece of the reply) |
| `approval_required` | `approval_id`, `kind` (`apply` or `linkedin_post`), `preview` |
| `done` | `message_id` |
| `error` | `message` |

## How the code is organised

```
com.careercopilot.career_copilot_backend
├── chat          ChatController, ChatService (the orchestrator), SseTurn (agent events -> SSE)
├── agent         CopilotAgent contract, AgentEvents, HelpResponder
│   ├── routing   Router: KeywordRouter, LlmRouter (LLM with keyword fallback)
│   ├── llm       LangChain4j agents, their @Tool classes, LlmAgentRunner, ScoringAi judge
│   └── stub      Scripted agents for running without an LLM
├── ai            Model factory (Gemini / Anthropic / Bedrock), prompts, conditions
├── approval      The human-in-the-loop gate and one ApprovalHandler per action kind
├── apply         Application drafts, job posting fetcher (SSRF-guarded), ApplySubmitter
├── linkedin      Guardrails, learning PDF, LinkedInPublisher (manual or API)
├── resume        Text extraction (PDF, DOCX, text), keyword match score
├── interview     Mock interview runs and results
├── application   Tracked applications and their status state machine
├── session       Chats and messages
├── upload        Upload service and API
├── storage       DocumentStore port: in-memory and DynamoDB adapters, DocumentRepository base
├── files         FileStorage port: local folder and S3 adapters
├── config        Properties, CORS, security (Cognito JWT), CurrentUser
└── seed          Demo data for local development
```

System prompts are in `src/main/resources/prompts/`.

## Tests

```bash
./mvnw verify
```

- `ApiFlowTest`: the frontend's HTTP calls end to end, including streaming and the approval gate.
- `LlmAgentFlowTest`: the LangChain4j path (router, agents, tool calls) with scripted fake models, no network.
- `SecurityTest`: 401 without a token; users cannot read each other's data.
- `DynamoDbDocumentStoreTest`: the DynamoDB adapter against DynamoDB Local (skipped when Docker is not running).
- `DocumentRepositoryTest`, `DomainRulesTest`, `JobPostingFetcherTest`: plain unit tests.

## Docker and deployment

```bash
docker build -t career-copilot-backend .
docker compose up --build app
```

GitHub Actions runs `ci.yml` on every push and pull request. `deploy.yml` deploys to ECS Fargate (manual trigger). The AWS setup is in [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## Honest limits

- Job boards (Greenhouse, Lever, Workday) have no public API for candidates to apply. After you approve, the app tracks the application as submitted and gives you the approved text and the link to finish there.
- Posting to LinkedIn through the API needs a LinkedIn developer app and a member token (`LINKEDIN_ACCESS_TOKEN`, `LINKEDIN_AUTHOR_URN`). Without them you copy the approved post yourself. The API path posts text only; the PDF is attached by hand.
