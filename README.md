<div align="center">

# Wayline Cargo Operations

**Cargo routing and package tracking for modern logistics operations.**

[Getting Started](#getting-started) · [API](#api) · [Usage](#usage)

![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.4.5-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

</div>

## Table of Contents

1. [About The Project](#about-the-project)
2. [Built With](#built-with)
3. [Getting Started](#getting-started)
4. [Usage](#usage)
5. [API](#api)
6. [Project Structure](#project-structure)
7. [Checks](#checks)
8. [Roadmap](#roadmap)
9. [Acknowledgments](#acknowledgments)

## About The Project

Wayline Cargo Operations is a full-stack dashboard for registering packages, searching shipments, managing flights, and finding available cargo routes.

The application combines a Spring Boot API with a React client and PostgreSQL persistence. On first startup, Flyway creates the database schema and the backend imports the bundled airport, flight, and package seed data. Later changes are stored in PostgreSQL.

### Key Features

- Register packages against source and destination airports
- Validate cargo restrictions and flight capacity
- Calculate the least expensive available route
- Apply a 50% surcharge to dangerous cargo
- Record prohibited-cargo attempts as security events
- Search and filter packages by ID, status, and weight
- Depart flights through the API

## Built With

- [Java 17](https://www.oracle.com/java/technologies/javase/jdk17-archive-downloads.html)
- [Spring Boot](https://spring.io/projects/spring-boot)
- [PostgreSQL](https://www.postgresql.org/) with [Flyway](https://flywaydb.org/)
- [React 19](https://react.dev/)
- [Vite](https://vite.dev/)
- [Lucide React](https://lucide.dev/)
- [Docker Compose](https://docs.docker.com/compose/)

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.9+
- Node.js 20+
- Docker Desktop with Docker Compose

### Quick Start with Docker

From the project root, build and start PostgreSQL and the Spring API:

```bash
docker compose up --build -d
```

The API is available at `http://localhost:8080`.

In a second terminal, install and start the React client:

```bash
cd client
npm install
npm run dev
```

Open `http://localhost:5173`.

### Host-based Development

Start only PostgreSQL:

```bash
docker compose up -d db
```

Then start the API:

```bash
cd server
mvn spring-boot:run
```

Override the database connection for a non-default host database:

```bash
DATABASE_URL=jdbc:postgresql://localhost:5432/cargo_logistics
DATABASE_USERNAME=cargo
DATABASE_PASSWORD=cargo
```

### Default Database

| Setting | Default |
| --- | --- |
| Database | `cargo_logistics` |
| Username | `cargo` |
| Password | `cargo` |
| PostgreSQL port | `5432` |
| API port | `8080` |
| Client port | `5173` |

<p align="right"><a href="#wayline-cargo-operations">back to top</a></p>

## Usage

Use the React dashboard to inspect airports, flights, packages, and operational results. The API can also be used directly.

### Register a Package

```bash
curl -X POST http://localhost:8080/api/packages/register \
  -H "Content-Type: application/json" \
  -d '{
    "cargoData": {
      "label": "Medical supplies",
      "source": "NYC",
      "destination": "LAX",
      "weight": 120,
      "category": "MEDICAL",
      "dangerous": false
    }
  }'
```

### Depart a Flight

```bash
curl -X PATCH http://localhost:8080/api/flights/1/depart
```

Package registration validates airport restrictions, flight status and capacity, and route availability before creating the shipment.

## API

| Method | Route | Purpose |
| --- | --- | --- |
| `GET` | `/api/data/all` | Get all seed and operational data |
| `GET` | `/api/data/airports` | List airports |
| `GET` | `/api/data/flights` | List flights |
| `GET` | `/api/data/packages` | List packages |
| `GET` | `/api/packages/search?id=&status=&minWeight=` | Search packages |
| `POST` | `/api/packages/register` | Register a package |
| `PATCH` | `/api/flights/{flightId}/depart` | Depart a flight |

### Registration Payload

```json
{
  "cargoData": {
    "label": "Medical supplies",
    "source": "NYC",
    "destination": "LAX",
    "weight": 120,
    "category": "MEDICAL",
    "dangerous": false
  }
}
```

<p align="right"><a href="#wayline-cargo-operations">back to top</a></p>

## Project Structure

```text
cargo-logistics/
├── client/                 # React + Vite dashboard
│   └── src/
├── server/                 # Spring Boot API
│   └── src/main/java/com/cargologistics/
└── docker-compose.yml      # API and PostgreSQL services
```

## Checks

Run the backend tests:

```bash
cd server
mvn test
```

Build the React client:

```bash
cd client
npm run build
```

## Roadmap

- Expand end-to-end API coverage
- Add authentication and role-based operations
- Improve dashboard filtering and route visualization
- Add container health and deployment documentation
- Add alternative route planning options (direct flights only, avoid X country, etc.)
- Security dashboard for handling prohibited attemps

<p align="right"><a href="#wayline-cargo-operations">back to top</a></p>

## Acknowledgments

- [Best-README-Template](https://github.com/othneildrew/Best-README-Template)
- [Spring Boot](https://spring.io/projects/spring-boot)
- [React](https://react.dev/)
- [PostgreSQL](https://www.postgresql.org/)
- [Vite](https://vite.dev/)

<p align="right"><a href="#wayline-cargo-operations">back to top</a></p>
