# Product Overview

## What is Dogan?

Dogan is a platform for **monitoring and viewing remote field devices** — hardware deployed outside a traditional office or data center. The server component (this project) acts as the central hub that receives data from devices in the field and makes it available to operators and client applications.

The name suggests a focus on **parking-related** or **mobile (Android-based)** edge devices, though the backend itself is domain-agnostic: it handles camera images, device health, and live video regardless of the specific business use case.

## What problem does it solve?

Organizations that deploy distributed devices — cameras, sensors, or similar equipment in parking lots, streets, warehouses, or other remote locations — face recurring challenges:

- **Visibility** — Is the device working? What is its camera showing right now?
- **Health awareness** — Is the battery low? Is connectivity poor? Is the device overheating?
- **Visual checks** — What did the camera last capture, and can an operator request a fresh image?

Dogan Server addresses these needs by providing a single, central place where devices report in and where authorized users can check status or view camera captures — without each team building their own storage infrastructure from scratch.

## How the pieces fit together

```
┌─────────────────┐         ┌──────────────────────┐         ┌─────────────────┐
│  Field devices  │ ──────► │  Dogan Server    │ ◄────── │  Client apps    │
│  (cameras,      │  send   │  (this project)      │  fetch  │  (mobile/web —  │
│   sensors)      │  data   │                      │  data   │   separate)     │
└─────────────────┘         └──────────────────────┘         └─────────────────┘
```

- **Field devices** upload camera snapshots and health readings.
- **Dogan Server** stores recent data and tracks which devices exist.
- **Client applications** (not part of this repository) let operators view captures and check device health.

## Who uses the system?

| Role | What they do |
|------|--------------|
| **Field devices** | Send camera images and report health metrics |
| **Operators / viewers** | Check device status and view or request the latest camera image |
| **Client application** | The app (mobile or web) that devices and operators interact with; connects to the server on their behalf |
| **Administrator** | Signs in to manage or oversee the system; intended for use through a companion admin interface |
| **Operations / IT** | Deploys and maintains the server on company infrastructure, manages access credentials, and ensures uptime |

Devices **register themselves automatically** the first time they send data. There is no manual onboarding or approval step in the current version — a new device simply appears once it starts reporting.

## Deployment model

Dogan Server is designed to be **self-hosted**: it runs on infrastructure you control (on-premise servers, private cloud, or edge locations) rather than as a multi-tenant SaaS product. This suits organizations that need data to stay on their own network or that operate in environments with limited cloud connectivity.

Data — device records, snapshot metadata, health readings, and stored images — is kept on the server with a **default retention period of seven days**, after which older information is automatically removed to manage storage growth.

## Relationship to other products

This repository contains **only the server backend**. It does not include:

- The operator or viewer mobile/web application
- An admin dashboard (though admin login is supported for a future or separate UI)
- Device firmware or hardware configuration tools

Those components are expected to exist as separate projects that connect to Dogan Server.

## One-sentence description

> Dogan Server is the backend hub for remote field device monitoring — it receives camera snapshots and health data from deployed devices, retains recent history, and enables live video viewing for operators who need real-time visibility.
