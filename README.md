# ISD Catalog — Catalogo Prodotti Amazon UK

Progetto per il corso di **Ingegneria dei Sistemi Distribuiti** — Università degli Studi di Catania.

Realizzazione di un sistema informativo per la gestione e consultazione di un catalogo prodotti ispirato ad Amazon UK, con applicazione concreta dei principali pattern architetturali del corso.

---

## Architettura

![Architettura del sistema](architettura.png)

---

## Stack tecnologico

| Layer | Tecnologia |
|-------|-----------|
| Backend | Java 17, Spring Boot 3.3.5, Spring Data JPA |
| Frontend | HTML5, CSS3, JavaScript vanilla (SPA), Chart.js |
| Persistenza | H2 in-memory, schema generato da Hibernate |
| Sicurezza | SCrypt (`lambdaworks/scrypt`), JWT HS256 (`auth0/java-jwt`) |
| AI | API Groq — modello `llama-3.1-8b-instant` |
| Build | Maven |

---

## Pattern implementati

| Pattern | Descrizione |
|---------|-------------|
| **Remote Facade** | `CatalogFacade` — unico punto di accesso REST al dominio |
| **DTO + Assembler** | `ProductDTO`, `ReviewDTO`, `AuthDTO` come record Java immutabili |
| **Protection Proxy** | `OncePerRequestFilter` — verifica JWT e permessi RBAC su ogni richiesta |
| **Authenticator** | Fase di login/registrazione ed emissione del token |
| **RBAC** | Gerarchia `USER → REVIEWER → ADMIN` con permessi granulari |
| **Rate Limiter** | Guava `RateLimiter` — 1 req/s su `/api/login` e `/api/register` |
| **Idempotent Receiver** | Impedisce recensioni duplicate per la stessa coppia `(username, productId)` |
| **Request Batch** | `POST /api/batch` — aggrega più operazioni in una singola richiesta HTTP |

---

## Requisiti

- Java 17+
- Maven 3.8+

---

## Avvio

```bash
cd isd-backend
mvn spring-boot:run
```

Al primo avvio il `ProductLoader` carica automaticamente **8.530 prodotti** e circa **30.000 recensioni** dal file CSV in circa 5–10 secondi.

L'applicazione è disponibile su: [http://localhost:8080](http://localhost:8080)

---

## Endpoint principali

| Metodo | URL | Descrizione |
|--------|-----|-------------|
| `POST` | `/api/register` | Registrazione utente |
| `POST` | `/api/login` | Login — restituisce token JWT |
| `GET` | `/api/products` | Catalogo paginato, filtrabile per categoria |
| `GET` | `/api/products/top-rating` | Top 10 prodotti per rating |
| `GET` | `/api/products/best-price` | Top 10 prodotti per prezzo |
| `GET` | `/api/products/search` | Ricerca testuale |
| `POST` | `/api/products/{id}/reviews` | Aggiunge una recensione |
| `PATCH` | `/api/products/{id}` | Modifica prodotto (ADMIN) |
| `POST` | `/api/batch` | Richiesta batch |
| `POST` | `/api/products/ai-search` | Ricerca semantica via LLM |

---

## Struttura del progetto

```
isd-backend/
├── src/main/java/com/unict/ids/
│   ├── auth/           # Authenticator, JwtConfig
│   ├── rbac/           # User, Role, Permission, Session, Registry
│   ├── proxy/          # ProtectionProxy
│   ├── ratelimit/      # RateLimiterFilter
│   ├── facade/         # CatalogFacade
│   ├── service/        # ProductService, ReviewService
│   ├── ai/             # AiSearchService
│   ├── idempotent/     # IdempotentReceiver
│   ├── assembler/      # ProductAssembler, ReviewAssembler
│   ├── dto/            # ProductDTO, ReviewDTO, AuthDTO, BatchRequest
│   ├── domain/         # Product, Review, UserEntity + Repository
│   └── loader/         # ProductLoader
└── src/main/resources/
    ├── prodotti_amazon.csv
    └── application.properties
```

---

## Autore

**Alessandro Passanisi** — Università degli Studi di Catania, Maggio 2026
