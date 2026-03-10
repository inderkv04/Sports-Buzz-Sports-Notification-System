# Sports Buzz – Distributed Sports Notification System

A distributed pub/sub notification system for sports updates, built with **Java/Spring Boot** and **React**, deployed on **AWS** with high availability (primary/secondary coordinators, multiple brokers, Route53 failover).

---

## Table of Contents

- [Overview](#overview)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Local Development](#local-development)
- [AWS Deployment](#aws-deployment)
- [Configuration](#configuration)
- [API Overview](#api-overview)
- [Docker](#docker)
- [Troubleshooting](#troubleshooting)

---

## Overview

**Sports Buzz** lets publishers send sports-related messages to topics; subscribers receive only the topics they subscribe to. The system is designed for:

- **High availability**: Primary and secondary coordinators with Route53 health checks and failover
- **Scalability**: Multiple brokers with leader election and replication
- **Resilience**: Coordinator sync, broker heartbeats, and message/topic replication across brokers

The domain **coordinator-sports-notification.click** is used in production to resolve to the active coordinator (primary or secondary) via AWS Route53.

---

## Architecture

```
                    ┌─────────────────────────────────────────────────────────┐
                    │                  Route53 (DNS Failover)                   │
                    │         coordinator-sports-notification.click             │
                    └───────────────────────────┬───────────────────────────────┘
                                                │
                    ┌───────────────────────────┴───────────────────────────────┐
                    │  Primary Coordinator (:8080)  ←→  Secondary Coordinator    │
                    │  - Broker registration         - Sync & heartbeat         │
                    │  - Leader election             - Failover                  │
                    └───────────────────────────┬───────────────────────────────┘
                                                │
                    ┌───────────────────────────┴───────────────────────────────┐
                    │  Brokers (Broker_1, Broker_2, Broker_3) – port 8080      │
                    │  - Topics, messages, subscribers                         │
                    │  - Leader handles publish/subscribe; others replicate     │
                    └───────────────────────────┬───────────────────────────────┘
                                                │
        ┌───────────────────────────────────────┼───────────────────────────────────────┐
        │                                       │                                       │
        ▼                                       ▼                                       ▼
   Publisher                              Subscriber Backend                      Subscriber UI
   (port 8080)                            (port 8091)                             (port 3000)
   - Gets leader from coordinator         - Proxies to coordinator/brokers        - React app
   - Publishes messages to leader        - Subscribes & receives push             - Topics & messages
```

### Components

| Component | Role | Default Port |
|-----------|------|--------------|
| **Coordinator** | Broker registration, leader election, health checks, primary/secondary sync | 8080 |
| **Broker** | Topics, messages, subscriber list; leader serves publish/subscribe; replication between brokers | 8080 |
| **Publisher** | Fetches leader from coordinator, publishes messages to topics | 8080 |
| **Subscriber Backend** | Registers with leader broker, subscribes to topics, receives and stores messages; exposes REST for UI | 8091 |
| **Subscriber UI** | React front-end to view topics, subscribe/unsubscribe, and see messages | 3000 |

---

## Project Structure

```
DS_final_submission/
├── README.md                 # This file
├── README.pdf                # Project documentation (PDF)
├── AWSTemplate.yaml         # CloudFormation: Route53, EC2 (coordinators, brokers, subscriber), security group, health checks
├── AWS_Publisher-main/      # Publisher service (Java/Spring Boot)
│   └── Publisher/
│       └── Publisher/       # Maven project, Dockerfile
├── AWS_Subscriber_Backend-main/  # Subscriber backend (Java/Spring Boot)
│   └── src/                 # Maven project, Dockerfile
├── AWS_Subscriber_UI-main/   # Subscriber web UI
│   └── subscriber-ui/       # React app (Create React App)
├── sports-notification/     # Coordinator + Broker (single codebase, profiles: coordinator | broker)
│   └── src/
│       ├── main/java/.../coordinator/
│       ├── main/java/.../broker/
│       └── dockerization/   # Dockerfiles for coordinator and broker
└── Docker tars/             # (Optional) Pre-built Docker images
```

---

## Prerequisites

- **Java 15+** (17 recommended for Docker images)
- **Maven 3.6+**
- **Node.js 16+** and **npm** (for Subscriber UI)
- **AWS CLI** (optional, for deploying `AWSTemplate.yaml`)
- **Docker** (optional, for containerized run)

---

## Local Development

### 1. Coordinator (sports-notification)

```bash
cd sports-notification
mvn clean package -DskipTests
# Run as coordinator (default port 8080)
java -jar target/sports-notification-1.0-SNAPSHOT.jar --spring.profiles.active=coordinator
```

### 2. Brokers (sports-notification)

Run one or more broker instances (different ports):

```bash
# Broker 1
java -jar target/sports-notification-1.0-SNAPSHOT.jar --spring.profiles.active=broker --server.port=8081 --coordinator.url=http://127.0.0.1:8080

# Broker 2 (another terminal)
java -jar target/sports-notification-1.0-SNAPSHOT.jar --spring.profiles.active=broker --server.port=8082 --coordinator.url=http://127.0.0.1:8080
```

Brokers register with the coordinator; the coordinator assigns a leader.

### 3. Publisher

```bash
cd AWS_Publisher-main/Publisher/Publisher
mvn clean package -DskipTests
# Point to local coordinator
java -jar target/Publisher-1.0-SNAPSHOT.jar
# Or set coordinator URL (in code it defaults to coordinator-sports-notification.click; override if needed)
```

Publisher runs on port **8080** by default; ensure it does not conflict with the coordinator if both run locally (e.g. run coordinator on 8080, publisher on another port via `--server.port=8083`).

### 4. Subscriber Backend

```bash
cd AWS_Subscriber_Backend-main
mvn clean package -DskipTests
java -jar target/Subscriber_jar/Subscriber.jar --coordinator.url=http://localhost:8080 --subscriber.url=http://localhost --server.port=8091
```

Backend runs on **8091** and registers with the coordinator, then the leader broker.

### 5. Subscriber UI

```bash
cd AWS_Subscriber_UI-main/subscriber-ui
npm install
# Point to Subscriber Backend (default in code is localhost:8080; override for 8091)
set REACT_APP_BACKEND_URL=http://localhost:8091
npm start
```

Open **http://localhost:3000**. Use query param for multiple subscribers, e.g. `?port=8091`.

---

## AWS Deployment

The file **AWSTemplate.yaml** defines:

- **Route53**: Hosted zone `coordinator-sports-notification.click`, A records with primary/secondary failover, health checks on `/coordinator/brokers` (port 8080).
- **EC2**: Primary coordinator, secondary coordinator, 3 brokers, subscriber instance(s); `t2.micro`, same AMI and key pair.
- **Security group**: Inbound 22 (SSH), 8080, 8091, 3000; outbound all.

### IAM role (recommended: no access keys anywhere)

This project uses the AWS SDK (EC2) inside the coordinator to discover instance IPs/tags. **Do not use long-lived access keys.** Instead:

- Create an IAM role (instance profile) and attach it to the EC2 instances running the coordinator.
- Give it the minimum permissions needed (typically `ec2:DescribeInstances` and `ec2:DescribeTags`).
- The AWS SDK will automatically pick up credentials from the instance profile (via `DefaultCredentialsProvider`).

**Example IAM policy** (attach to the role used as the EC2 instance profile for coordinator instances):

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "ec2:DescribeInstances",
        "ec2:DescribeTags"
      ],
      "Resource": "*"
    }
  ]
}
```

**Local development** (no EC2): use `~/.aws/credentials` or set `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY` only when running the app; never commit them.

### Deploy stack

1. Upload or paste `AWSTemplate.yaml` in **AWS CloudFormation**.
2. Create stack; ensure key pair `coordinator-key-pair` and VPC/subnet IDs match your account (or adjust the template).
3. After creation, deploy Coordinator, Broker, Publisher, and Subscriber services on the corresponding EC2 instances (e.g. via Docker or JARs).
4. Applications use **coordinator-sports-notification.click** to reach the active coordinator; Route53 fails over to the secondary if the primary is unhealthy.

---

## Configuration

| Component | Key config | Example |
|-----------|------------|--------|
| Coordinator | `server.port` | 8080 |
| Broker | `server.port`, `coordinator.url` | 8081, `http://coordinator-sports-notification.click:8080` |
| Publisher | Coordinator URL (in code) | `http://coordinator-sports-notification.click:8080` |
| Subscriber Backend | `coordinator.url`, `subscriber.url`, `server.port` | 8091 |
| Subscriber UI | `REACT_APP_BACKEND_URL` | `http://localhost:8091` or your backend URL |

---

## API Overview

### Coordinator (`/coordinator`)

- `GET /coordinator/brokers` – List brokers (used by Route53 health check)
- `GET /coordinator/leader` – Current leader broker
- `POST /coordinator/register` – Broker registration
- `POST /coordinator/heartbeat` – Broker heartbeat
- `POST /coordinator/coordinator-heartbeat` – Secondary coordinator heartbeat
- `POST /coordinator/sync-data` – Sync state from secondary to primary

### Broker (`/broker`)

- `POST /broker/register-publisher` – Register publisher
- `POST /broker/register-subscriber` – Register subscriber
- `POST /broker/publish` – Publish message (Packet) to a topic
- `PUT /broker/subscribe` – Subscribe to topic
- `PUT /broker/unsubscribe` – Unsubscribe from topic
- `GET /broker/gettopics?subscriberConnectionURL=...` – Topics for subscriber

### Subscriber Backend

- `GET /subscriber/getSubscriberId` – Subscriber ID
- `GET /subscriber/getTopics?subscriberUrl=...` – Topics from broker
- `POST /subscriber/subscribe` – Subscribe (body: `{ "topic": "..." }`)
- `POST /subscriber/unsubscribe` – Unsubscribe
- Messages are pushed to the subscriber URL and can be fetched via backend endpoints used by the UI.

---

## Docker

- **Publisher**: `AWS_Publisher-main/Publisher/Publisher/Dockerfile` – expects JAR at `out/artifacts/Publisher-1.0-SNAPSHOT.jar`, exposes 8080.
- **Subscriber Backend**: `AWS_Subscriber_Backend-main/Dockerfile` – expects `out/artifacts/Subscriber_jar/Subscriber.jar`, uses coordinator URL and EC2 metadata for `subscriber.url`, exposes 8080 (overridable).
- **Coordinator / Broker**: `sports-notification/src/dockerization/coordinator/Dockerfile` and `broker/Dockerfile` – build JAR from `sports-notification`, then run with appropriate profile and `coordinator.url` for broker.

Build JARs with Maven before building Docker images where the Dockerfile copies a pre-built JAR.

---

## Troubleshooting

1. **Publisher/Subscriber cannot reach coordinator**  
   - Locally: use `http://localhost:8080` or `http://127.0.0.1:8080`.  
   - On AWS: ensure security group allows 8080 and that coordinator hostname is `coordinator-sports-notification.click` or the EC2 host/IP you use.

2. **No leader broker**  
   - Start at least one broker and let it register with the coordinator. Check coordinator logs and `GET /coordinator/brokers`, `GET /coordinator/leader`.

3. **Subscriber UI shows no data**  
   - Set `REACT_APP_BACKEND_URL` to the Subscriber Backend URL (e.g. `http://localhost:8091`).  
   - Ensure the backend is running and registered with the leader broker; then subscribe to a topic and have the publisher send messages.

4. **Route53 health check failing**  
   - Ensure the coordinator responds with HTTP 200 on `GET /coordinator/brokers` on port 8080 from the internet (security group and NACL must allow it).

5. **Port conflicts**  
   - Coordinator and Publisher both default to 8080. Run one on a different port (e.g. `--server.port=8083` for publisher) or run on different machines.

---

## License & Documentation

For full project report and design details, see **README.pdf** in this repository.
