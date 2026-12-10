# Spring AI Integration

A Spring Boot chatbot project that demonstrates calling an OpenAI chat model with Spring AI, building prompts from templates, converting model replies into Java types, adding conversation memory, and grounding answers in documents retrieved from pgvector. The configured model is `gpt-4o-mini`.

## Chat memory and retrieval

- **Custom RAM-based chat memory.** The console demo on `main` uses Spring AI's `MessageWindowChatMemory` with a custom limit of 10 messages. This window keeps recent turns in memory for follow-up questions.

## System Architecture

### AI chatbot with pgvector RAG

The `rag` profile adds pgvector retrieval to the local chatbot. PostgreSQL stores document embeddings, and H2 continues to store conversation memory. The bundled sample documents are each one short chunk.

```text
DOCUMENT INGESTION                 QUESTION ANSWERING
When documents are loaded          For each user question

    Source documents                     User question
            │                                  │
            ▼                                  │
  Prepare document chunks                       ├── Original question ─┐
            │                                  ▼                      │
   Embed each chunk                   Embed the question              │
            │ Store text + vectors             │ Query vector         │
            ▼                                  ▼                      │
┌─────────────────────────────────────────────────────────────────┐   │
│ PostgreSQL + pgvector                                           │   │
│ Rank chunks by semantic similarity. Return up to Top-K          │   │
│ matches that meet the similarity threshold.                     │   │
└─────────────────────────────────────────────────────────────────┘   │
            │ Retrieved chunk text             ┌──────────────────────┘
            ▼                                  ▼
┌─────────────────────────────────────────────────────────────────┐
│ Spring AI RAG · QuestionAnswerAdvisor                           │
│ Combine the original question with the retrieved chunk text.    │
└─────────────────────────────────────────────────────────────────┘
            │ Augmented prompt
            ▼
      AI chat model
            │
            ▼
Answer grounded in the retrieved context
```

Top-K limits the number of matching chunks. The similarity threshold filters those matches before their text is added to the prompt.

## Run locally

You need JDK 17 or later and an OpenAI API key. The project uses Spring Boot 4.0.2 and Spring AI 2.0.0-M2. Run these commands from the project root on macOS or Linux. The Maven Wrapper downloads Maven if needed.

```bash
read -rs 'OPENAI_API_KEY?OpenAI API key: '
export OPENAI_API_KEY
./mvnw spring-boot:run '-Dspring-boot.run.arguments=--spring.ai.openai.api-key=${OPENAI_API_KEY}'
```

The key-entry command above uses Zsh. In Bash, use `read -rs -p 'OpenAI API key: ' OPENAI_API_KEY` for the first line. The application uses port `8080` by default. The chatbot examples use H2 for JDBC chat memory. The optional `rag` profile uses the PostgreSQL/pgvector service in `docker-compose.yml`.

## Try the API

Send a plain-text prompt and receive a plain-text reply.

```bash
curl http://localhost:8080/api/chat \
  -H 'Content-Type: text/plain' \
  --data 'Explain Spring AI in one paragraph.'
```

Request a structured reply. Spring serializes the Java list as a JSON array.

```bash
curl -G http://localhost:8080/chatList \
  --data-urlencode 'message=List three cities in India'
```

| Method | Path | Input | Response |
| --- | --- | --- | --- |
| POST | `/api/chat` | Plain-text body | Model reply as text |
| GET | `/AI/chat/{prompt}` | Prompt as a path variable | Model reply as text |
| GET | `/movieInfo` | Optional `movieName`, defaults to `The Matrix` | Movie information as text |
| GET | `/generate-recipe` | Optional `foodName` and `question`, default to `pizza` and `What are the ingredients` | JSON object with an `answer` field |
| GET | `/chat` | Optional `message`, defaults to `Top 5 cities in India` | Model reply as text |
| GET | `/chatList` | Optional `message`, defaults to `Top 5 cities in India` | JSON array of strings |
| GET | `/chatMap` | Optional `message` | JSON object converted to a Java map |
| GET | `/director-movie-service` | Required `directorName` | Movie results with `title` and `year` string fields |
| POST | `/api/chat/send` | Plain-text body and optional `conversationId` query parameter | Model reply as text and an `X-Conversation-Id` header |
| GET | `/api/chat/sessions` | No parameters | Conversation IDs as a JSON array |
| GET | `/api/chat/sessions/{conversationId}` | Conversation ID | Stored messages for that conversation as a JSON array |

## Try the RAG demo

From the project root in VS Code, start PostgreSQL with Docker Compose. Wait for the readiness check before starting the app.

```bash
docker compose up -d postgres
until docker compose exec -T postgres pg_isready -h localhost -U myuser -d mydb; do
  sleep 1
done
```

Start the app with the `rag` profile. Use the API key setup from **Run locally** in the same terminal first. If the base app is already running on port `8080`, stop it before starting this profile.

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=rag \
  '-Dspring-boot.run.arguments=--spring.ai.openai.api-key=${OPENAI_API_KEY}'
```

From another terminal, load the three bundled sample documents, inspect the semantic matches, and ask the chatbot a question.

```bash
curl -fsS -X POST http://localhost:8080/api/rag/samples

curl -fsS -G http://localhost:8080/api/rag/search \
  --data-urlencode 'query=iPhone 15 A16 Bionic chip and 48-megapixel camera'

curl -fsS -G http://localhost:8080/api/rag/ask \
  --data-urlencode 'question=Which chip powers the iPhone 15?'
```

The load endpoint returns `{"loaded":3}`. Reloading updates the same sample records. The search endpoint returns matching documents, and the ask endpoint uses the retrieved text to answer. The iPhone 15 sample identifies the chip as the A16 Bionic.

### Change Top-K

Stop Spring Boot with **Ctrl+C** and restart it with the override below. pgvector retains the samples across application restarts.

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=rag \
  '-Dspring-boot.run.arguments=--spring.ai.openai.api-key=${OPENAI_API_KEY} --app.rag.top-k=3'
```

Run the search or ask command again. Both endpoints can now retrieve up to three chunks. The defaults in `application-rag.properties` are Top-K `1` and a similarity threshold of `0.78`. To adjust the threshold for a query that returns too few matches, add `--app.rag.similarity-threshold=0.5` to the Spring Boot arguments.

## Try a conversation with memory

Send two messages using the same `conversationId`, then fetch the stored messages.

```bash
curl 'http://localhost:8080/api/chat/send?conversationId=demo-travel' \
  -H 'Content-Type: text/plain' \
  --data 'I am planning a trip to Pune.'

curl 'http://localhost:8080/api/chat/send?conversationId=demo-travel' \
  -H 'Content-Type: text/plain' \
  --data 'Which city did I mention?'

curl http://localhost:8080/api/chat/sessions/demo-travel
```

The default H2 database is in memory, so its chat history lasts for the lifetime of the application process.

## How the code fits together

- **Basic chat and prompt templates.** The controllers in `controller/basiccontroller` use the shared `ChatClient` configured in `AppConfig`. It loads its default system message from `system_message.txt`. `MovieService` fills in the movie name in `prompts/movie-template.st`, and `RecipeGeneratorImpl` fills in the food name and question in its recipe prompt.
- **Structured responses.** `controller/structureoutputcontroller/AIController` builds its own `ChatClient` from the injected builder. It uses `ListOutputConverter` for string lists, `MapOutputConverter` for maps, and `ParameterizedTypeReference<List<Movie>>` to supply the movie list's Java type to `entity()`.
- **In-memory chat.** `MessageWindowChatMemoryService` attaches a `MessageChatMemoryAdvisor` with a 10-message window. The console startup runner in `SpringAiApplication` is disabled by default.
- **JDBC chat memory.** `POST /api/chat/send` uses a JDBC-backed 10-message window. If you omit `conversationId`, the server creates one and returns it in the `X-Conversation-Id` response header. Pass that ID as the `conversationId` query parameter for follow-up prompts. The H2 schema limits IDs to 36 characters. The session list and message history return empty arrays when no records match.
