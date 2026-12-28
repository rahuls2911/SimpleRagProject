# SimpleRAGProject

A Retrieval-Augmented Generation (RAG) application built with **Spring Boot 4.x** and **Spring AI**. It ingests PDF documents, stores their embeddings in a **PostgreSQL + pgvector** vector store, and answers user questions using **OpenAI** models — grounding responses strictly in the retrieved context.

---

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        INGESTION (Offline)                       │
│                                                                  │
│  src/main/resources/docs/*.pdf                                   │
│         │                                                        │
│         ▼                                                        │
│  PagePdfDocumentReader  ──►  Document (one per page)             │
│         │                                                        │
│         ▼                                                        │
│  TokenTextSplitter (chunkSize=1000)  ──►  List<Document>         │
│         │                                                        │
│         ▼                                                        │
│  VectorStore.add(docs)                                           │
│         │                                                        │
│         ▼                                                        │
│  OpenAI text-embedding-3-small  ──►  pgvector (PostgreSQL)       │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                        QUERY (Online)                            │
│                                                                  │
│  POST /learning/query  { "query": "..." }                        │
│         │                                                        │
│         ▼                                                        │
│  QueryController ──► QueryService                                │
│         │                                                        │
│         ▼                                                        │
│  vectorStore.similaritySearch(topK=4)                            │
│         │                                                        │
│         ▼                                                        │
│  Build prompt: systemPrompt + context + question                 │
│         │                                                        │
│         ▼                                                        │
│  ChatClient (OpenAI gpt-4.1-mini)  ──►  ResponseDto              │
└─────────────────────────────────────────────────────────────────┘
```

### Key Components

| Layer | Class | Responsibility |
|---|---|---|
| Entry | `RagLearningApplication` | Spring Boot main class |
| Web | `QueryController` | Exposes `POST /query` endpoint |
| Service | `QueryService` | Retrieves context, builds prompt, calls LLM |
| Service | `DocumentReaderService` | Loads PDFs, chunks, embeds into vector store |
| Config | `BeanConfiguration` | Provides `ChatClient` bean |
| DTO | `QueryDto` / `ResponseDto` | Request/response payloads |

### Tech Stack

- **Java 17**, **Spring Boot 4.2.1**
- **Spring AI 2.0.2**
- **OpenAI** — `gpt-4.1-mini` (chat), `text-embedding-3-small` (embeddings)
- **PostgreSQL + pgvector** — vector store with HNSW index, cosine distance
- **Lombok** — boilerplate reduction
- **Maven** — build tool

---

## How the RAG Pipeline Was Built

### Step 1 — Project Setup

- Created a Spring Boot project with Java 17.
- Added Spring AI BOM (`spring-ai-bom` version `2.0.2`) to `pom.xml` for dependency management.
- Added dependencies:
  - `spring-ai-starter-model-openai` — OpenAI chat + embedding models
  - `spring-ai-starter-vector-store-pgvector` — pgvector-backed `VectorStore`
  - `spring-ai-pdf-document-reader` — PDF parsing
  - `spring-boot-starter-data-jpa`, `spring-boot-starter-jdbc`, `postgresql` — database
  - `spring-boot-starter-webmvc` — REST API
  - `lombok` — annotations

### Step 2 — Configure External Services

In `application.properties`:

```properties
# OpenAI
spring.ai.openai.api-key=<your-key>
spring.ai.openai.chat.options.model=gpt-4.1-mini
spring.ai.openai.embedding.options.model=text-embedding-3-small

# PostgreSQL
spring.datasource.url=jdbc:postgresql://localhost:5432/learning
spring.datasource.username=postgres
spring.datasource.password=<password>

# pgvector
spring.ai.vectorstore.pgvector.initialize-schema=true
spring.ai.vectorstore.pgvector.index-type=HNSW
spring.ai.vectorstore.pgvector.distance-type=COSINE_DISTANCE
spring.ai.vectorstore.pgvector.dimensions=1536

# App
app.init-data=false
server.port=8191
spring.mvc.servlet.path=/learning
```

- `initialize-schema=true` auto-creates the `vector_store` table on startup.
- `dimensions=1536` matches `text-embedding-3-small` output size.
- `app.init-data` controls whether PDFs are re-ingested on startup (set `true` once to populate the store, then `false` to avoid duplicates).

### Step 3 — Ingestion Pipeline (`DocumentReaderService`)

`@PostConstruct loadConfiguration()` runs once at startup:

1. Reads all PDFs from `classpath*:docs/*.pdf` via `@Value`.
2. For each PDF, creates a `PagePdfDocumentReader` with `withPagesPerDocument(1)` — one `Document` per page.
3. Splits pages into ~1000-token chunks using `TokenTextSplitter`.
4. Collects all chunks and calls `vectorStore.add(docs)`.
5. Spring AI automatically embeds each chunk with `text-embedding-3-small` and stores vectors in pgvector.

### Step 4 — Chat Client Bean (`BeanConfiguration`)

```java
@Bean
public ChatClient chatClient(ChatClient.Builder builder) {
    return builder.build();
}
```

Spring AI auto-configures the builder with the OpenAI chat model; this just exposes it as a bean for injection.

### Step 5 — Query Pipeline (`QueryService`)

`query(String question)` performs retrieval + generation:

1. **Retrieve** — `vectorStore.similaritySearch(SearchRequest.builder().query(question).topK(4).build())` embeds the question and returns the 4 most similar chunks.
2. **Build context** — concatenates retrieved document texts into a `context:{...}` block.
3. **Prompt** — combines a system prompt (HR chatbot persona, answer-only-from-context rule, formatting rules) with the context + question as the user message.
4. **Generate** — `chatClient.prompt(systemPrompt).user(...).call().content()` returns the LLM response.
5. Wraps the answer in `ResponseDto`.

### Step 6 — REST Endpoint (`QueryController`)

```http
POST /learning/query
Content-Type: application/json

{ "query": "What is the leave policy?" }
```

Returns:

```json
{ "response": "..." }
```

---

## Project Structure

```
SimpleRagProject/
├── pom.xml
├── src/main/
│   ├── java/com/learning/RagLearning/
│   │   ├── RagLearningApplication.java
│   │   ├── config/
│   │   │   └── BeanConfiguration.java
│   │   ├── controllers/
│   │   │   └── QueryController.java
│   │   ├── dto/
│   │   │   ├── QueryDto.java
│   │   │   └── ResponseDto.java
│   │   └── services/
│   │       ├── DocumentReaderService.java
│   │       └── QueryService.java
│   └── resources/
│       ├── application.properties
│       ├── docs/
│       │   └── OfferLetter.pdf
│       ├── static/
│       └── templates/
└── README.md
```

---

## Running the Application

### Prerequisites

- Java 17+
- PostgreSQL running locally with `pgvector` extension enabled
- OpenAI API key

### Steps

1. **Create the database** (if not exists):

   ```sql
   CREATE DATABASE learning;
   CREATE EXTENSION IF NOT EXISTS vector;
   ```

2. **Configure credentials** in `src/main/resources/application.properties`:
   - `spring.ai.openai.api-key`
   - `spring.datasource.password`

3. **Ingest documents** — set `app.init-data=true` in `application.properties`, start the app once, then set it back to `false`.

4. **Run**:

   ```bash
   ./mvnw spring-boot:run
   ```

5. **Query**:

   ```bash
   curl -X POST http://localhost:8191/learning/query \
     -H "Content-Type: application/json" \
     -d '{"query": "What is the salary mentioned in the offer letter?"}'
   ```

---

## Design Decisions & Notes

- **Page-level reading first, then token splitting** — preserves document structure while keeping chunks within embedding model limits.
- **topK=4** — balances context richness vs. token cost; tune based on document size.
- **System prompt constraints** — forces the model to answer only from retrieved context, reducing hallucination.
- **`app.init-data` flag** — prevents duplicate embeddings on every restart; flip to `true` only when documents change.
- **HNSW index + cosine distance** — efficient approximate nearest-neighbor search for 1536-dim embeddings.
