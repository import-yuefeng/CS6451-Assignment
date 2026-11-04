# Roam Car Rental

**CS6451 group project.** Roam is a car rental management system. Customers search, price and reserve vehicles. Staff hand over keys and close returned cars, and managers manage the fleet and publish pricing rules.

**Contents:** [Team](#team) · [Features](#features) · [Subsystems](#subsystems) · [Design Patterns](#design-patterns) · [Tech Stack](#tech-stack) · [How to Run](#how-to-run) · [Documentation](#documentation) · [Design Diagrams](#design-diagrams) · [Weekly Updates](#weekly-project-updates)

## Team

| Member | Roles |
|---|---|
| Thomas | Project Manager, Documentation Manager, Programmer |
| Tom | Tester, DevOps, Programmer |
| Jagrutii | Business Analyst / Requirements Engineer, Technical Lead, Programmer |
| Snehal | Architect, Systems Analyst, Designer, Programmer |

## Features

- **Fleet:** add cars, change their status (available, maintenance, …), and look up a VIN, per vehicle class and branch.
- **Customer eligibility:** age, license, rental history and payment checks before a booking.
- **Pricing:** a plug-in pipeline that managers can reorder and switch on or off:
  `base rate → season → rental length → loyalty → young driver → one-way fee → add-ons → tax`
- **Booking:** the full rental lifecycle (reserve → pick up → return → close, or cancel), with add-ons such as GPS and protection cover.
- **Payment:** a €300 card hold on reserve, released on cancel or close; extra charges are taken on return (simulated).
- **Web frontend:** a React app for customers and a staff console.

## Subsystems

The backend lives in `backend/src/main/java/org/roam/rental/`, one package per subsystem.

### Core subsystems

| Subsystem | Package | What it does | Main parts |
|---|---|---|---|
| **Booking** | `booking` | Rental lifecycle: reserve, view, change, cancel; staff check-out, inspection and close | `BookingService`, `BookingFactory` / `StandardBookingFactory` (Factory Method), `BookingRecord` (Builder), `ReturnCharges`, `D1BookingAdapter` (Adapter) |
| ↳ Return charges | `booking.charges` | Charges added when a car comes back, each wrapping the bill (Decorator) | `ReturnBill`, `BookedRental`, `ChargeDecorator`, `LateReturnCharge`, `RefuelCharge`, `DamageCharge`, `TaxOnCharges` |
| ↳ Booking state | `booking.state` | One class per booking status (State pattern) | `BookingState`, `ReservedState`, `PickedUpState`, `ReturnedState`, `ClosedState`, `CancelledState` |
| **Customer** | `customer` | Driver eligibility, license upload, staff customer list, unblocking | `CustomerService`, `CustomerRecord`, `D1CustomerRepository` |
| ↳ Eligibility | `customer.eligibility` | Eligibility checks run as a chain (Chain of Responsibility) | `EligibilityChain`, `AgeCheck`, `LicenseCheck`, `HistoryCheck`, `PaymentCheck` |
| **Pricing** | `pricing` | Quotes through a plug-in pipeline; managers publish rules and season bands | `PricingService`, `PricingPipeline`, `PricingRule` plug-ins (Strategy): Base, Season, Length, Loyalty, Young driver, One-way, Add-ons, Tax |
| **Fleet** | `fleet` | Cars: add, view, change status (available, maintenance, …), VIN lookup | `FleetService`, `VehicleCreator` (Factory Method): `AvailableVehicleCreator`, `IntakeVehicleCreator`, `D1VehicleRepository` |
| **Catalog** | `catalog` | Branches, vehicle classes, availability search, protections and add-ons | `CatalogService`, `TripRules`, `D1CatalogRepository` (cached) |
| **Payment** | `payment` | Card hold on reserve, release on cancel, extra charges on close (simulated) | `PaymentService`, `PaymentRecord`, `D1PaymentRepository`, `PaymentGateway` / `MockCardProviderAdapter` (Adapter) |
| ↳ Payment interceptors | `payment.interceptor` | Audit and fraud rules around every card operation (Interceptor) | `PaymentDispatcher`, `ConcretePaymentDispatcher`, `PaymentInterceptor`, `PaymentContext`, `AuditLogInterceptor`, `ChargeLimitInterceptor` |

### Supporting packages

| Package | What it does |
|---|---|
| `auth` | Sign-in, sessions and roles (customer, staff, manager) |
| `common` | Shared code: database client for Cloudflare D1 (`D1Client`), error handling, `Money` |

## Design Patterns

| Pattern | Where | Why |
|---|---|---|
| **State** | `booking.state` | Each booking status decides which actions are allowed (change, cancel, pick up, return, close) |
| **Chain of Responsibility** | `customer.eligibility` | Eligibility checks run one after another; new checks plug in without changing the others |
| **Strategy** | `pricing` (`PricingRule`) | Each pricing rule is its own class, so rules can be added, reordered or switched off |
| **Factory Method** | `BookingFactory`, `VehicleCreator` | One place to create valid bookings and cars (available or intake) |
| **Builder** | `BookingRecord` | Builds a booking record with many optional fields step by step |
| **Adapter** | `D1BookingAdapter`, `D1…Repository`, `MockCardProviderAdapter` | Each subsystem talks to an interface; the adapter translates it to Cloudflare D1 queries, or to the card provider's own API |
| **Decorator** | `booking.charges` | Each return charge (late, refuel, damage, tax) wraps the bill and adds to it, so charges combine in any mix without one class per combination |
| **Interceptor** | `payment.interceptor` | Audit and fraud rules plug in around every card operation without changing `PaymentService` |

## Tech Stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Maven |
| Frontend | React 19, TypeScript, Vite |
| Database | Cloudflare D1 (SQLite) |
| CI | GitHub Actions, SonarQube |

## How to Run

**Prerequisites:** Java 21, Node 22+, and a `backend/.env` file with `DB_URL` and `DB_SECRET` (ask the team; it is never committed).

```bash
# 1. Backend (http://localhost:8080)
cd backend
./mvnw spring-boot:run

# 2. Frontend (http://localhost:5173), in a second terminal
cd frontend
npm install
npm run dev

# Run the backend tests
cd backend
./mvnw test
```

## Documentation

| Document | What it covers |
|---|---|
| [Requirements](<Car Rental Management System – Requirements.pdf>) | Requirements and use cases |
| [Project brief](<Project Brief.pdf>) | Assignment brief |
| [REST API](docs/API.md) | Every endpoint, with examples |
| [Database schema](docs/schema.sql) | Tables and keys |
| [Frontend guide](frontend/DEVELOPMENT.md) | Running and developing the frontend |

## Design Diagrams

Hand-drawn by Snehal. Click a diagram to open it full size.

| 1. Use Case | 2. Package |
|:---:|:---:|
| <a href="diagrams/hand-drawn/1-use-case.jpeg"><img src="diagrams/hand-drawn/1-use-case.jpeg" width="400" alt="Use Case Diagram"></a> | <a href="diagrams/hand-drawn/2-package.jpeg"><img src="diagrams/hand-drawn/2-package.jpeg" width="400" alt="Package Diagram"></a> |
| **3. Component** | **4. Class** |
| <a href="diagrams/hand-drawn/3-component.jpeg"><img src="diagrams/hand-drawn/3-component.jpeg" width="400" alt="Component Diagram"></a> | <a href="diagrams/hand-drawn/4-class.jpeg"><img src="diagrams/hand-drawn/4-class.jpeg" width="400" alt="Class Diagram"></a> |
| **5. ER** | **6. Communication** |
| <a href="diagrams/hand-drawn/5-er.jpeg"><img src="diagrams/hand-drawn/5-er.jpeg" width="400" alt="ER Diagram"></a> | <a href="diagrams/hand-drawn/6-communication.jpeg"><img src="diagrams/hand-drawn/6-communication.jpeg" width="400" alt="Communication Diagram"></a> |
| **7. Deployment** | **8. State** |
| <a href="diagrams/hand-drawn/7-deployment.jpeg"><img src="diagrams/hand-drawn/7-deployment.jpeg" width="400" alt="Deployment Diagram"></a> | <a href="diagrams/hand-drawn/8-state.jpeg"><img src="diagrams/hand-drawn/8-state.jpeg" width="400" alt="State Diagram"></a> |

## Weekly Project Updates

### 25/09/2026

| Team Member | Contributions | Issues Arising | Plan for Next Week |
|---|---|---|---|
| Member 1 - Thomas | Project Manager, Documentation Manager, Programming | Scope | Complete a suitable amount of general work to develop the project, and collaboratively refine next week |
| Member 2 - Tom | Testing, DevOps, Programming, Architecture to define the classes | Scope | Complete a suitable amount of work to develop the project, and collaboratively refine next week |
| Member 3 - Jagrutii | Business Analyst/Requirements Engineer, Technical Lead, Programming | Scope | Complete a suitable amount of work to develop the project, and collaboratively refine next week |
| Member 4 - Snehal | Architect, Systems Analyst, Designer, Programming | Scope | Complete a suitable amount of work to develop the project, and collaboratively refine next week |
| **Notes** | | |We will organise a date and time to meet up that suits everybody's schedule |

### 28/10/2026

| Team Member | Contributions | Issues Arising | Plan for Next Week |
|---|---|---|---|
| Member 1 - Thomas | | | |
| Member 2 - Tom | | | |
| Member 3 - Jagrutii | **Payments:** card gateway with the Adapter pattern (`PaymentGateway`, `MockCardProviderAdapter`, `MockCardProvider`), payments table migration, and the Interceptor pattern (dispatcher, audit log, €5,000 charge limit) (PRs #6, #7). **Customer:** eligibility checks as a Chain of Responsibility (PR #2); refactored `CustomerService` with Replace Conditional with Polymorphism, removing three switches (cyclomatic complexity 27 → 18) (PR #8). **Quality:** fixed three SonarCloud quality-gate failures (coverage twice, log injection). **Tests:** payment, interceptor, eligibility boundary and `CustomerService` tests. **Diagrams:** payment state chart, payment and customer pattern diagrams with OCL. | SonarCloud coverage gate failed when changed code had no tests | Requirements, quality attributes and metrics sections of the report |
| Member 4 - Snehal | **Design:** drew the Use Case, Package, Component, Class, ER, Communication, Deployment and State diagrams and added them to the README. **Booking:** added a Builder for `BookingRecord` with `BookingRecordBuilderTest`, and turned the D1 booking repository into an Adapter (`D1BookingAdapter`), which now builds records with the Builder. Refactored `ReturnCharges` into a Decorator (`booking.charges`: late, refuel, damage and tax charges wrap the booked rental) with `ReturnChargesTest` and `ReturnBillDecoratorTest`. **Payment:** added the payment subsystem (`PaymentService` hold / release / settle, `PaymentKind`, `PaymentRecord`, `PaymentRepository`, `D1PaymentRepository`) with `PaymentServiceTest`. **Fleet:** restored the full VIN error message. **Docs:** updated the README (tech stack, how to run, documentation links). | Some diagrams no longer matched the code (class diagram arrows, `auth` package and its cycles, booking foreign keys in the ER diagram); the Decorator refactor was still uncommitted | Fix the diagrams against the code, commit the Decorator, draw the booking state chart, and write the architecture, analysis and recovered blueprints sections of the report |
| **Notes** | | | |
