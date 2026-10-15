---
pdf_options:
  format: A4
  margin: 20mm
  printBackground: true
---

# Smart-Bill App: Complete Project Flowchart

## 1. Project Overview
Smart-Bill App is an expense-sharing platform that simplifies group expenses and optimizes peer-to-peer debt settlements. Key features include OTP-based registration and password resets, group expense tracking, debt simplification algorithms, and a consensus-based voting system for closing trips.

## 2. Technology Stack
- **Frontend**: Thymeleaf, HTML5, CSS3, JavaScript, Vis-Network (Graph Visualization)
- **Backend**: Java, Spring Boot, Spring Security, Spring Web, Spring Data JPA, JavaMailSender
- **Database**: MySQL

## 3. High-Level Architecture
This diagram outlines the complete end-to-end architecture from the User Interface down to the MySQL Database.

```mermaid
flowchart TD
    UI[Frontend: Browser / Thymeleaf] -->|HTTP Requests| RC[REST Controllers & Web Controller]
    RC -->|Calls| SEC[Spring Security / Auth Filter]
    SEC -->|Proceeds| SVC[Service Layer / Business Logic]
    SVC -->|Data Access| REPO[Repository Layer / Spring Data JPA]
    REPO -->|SQL Queries| DB[(MySQL Database)]
    
    subgraph Controllers
        direction LR
        AuthController
        WebController
        GroupController
        ExpenseController
        VoteController
        LiveSyncController
    end
    
    subgraph Services
        direction LR
        UserService
        EmailService
        GroupService
        ExpenseService
        DebtSimplifierService
        TripClosureService
    end
    
    RC -.- Controllers
    SVC -.- Services
```

## 4. Complete Application Flow
This flowchart shows the overall journey of a user using the application.

```mermaid
flowchart TD
    START((START)) --> A[User opens application]
    A --> B{Is user authenticated?}
    B -- NO --> C[WebController returns 'landing' page]
    B -- YES --> D[WebController returns 'index' dashboard]
    
    C --> E[User clicks Login or Register]
    E --> F[Auth Flow: OTP Registration / Login]
    F --> D
    
    D --> G[User creates or selects a Group]
    G --> H[User adds an Expense]
    H --> I[System calculates individual splits]
    I --> J[DebtSimplifierService calculates optimal settlement graph]
    J --> K[Frontend visualizes debt graph via Vis-Network]
    
    K --> L[Group members vote to close the trip]
    L --> M{Consensus Reached?}
    M -- NO --> N[Wait for all approvals]
    M -- YES --> O[Trip status changed to CLOSED]
    O --> P[Group settled]
    P --> END((END))
```

## 5. Registration & Email Verification (OTP) Flow
This module flow handles secure user onboarding using OTP.

```mermaid
flowchart TD
    START((START)) --> A[User submits name, email, password]
    A -->|POST /api/auth/send-otp| B[AuthController]
    B --> C[UserService checks if email exists]
    C -->|If Exists| D[Return Error: Email in use]
    C -->|If New| E[UserService generates 6-digit OTP]
    E --> F[Save OTP to OtpToken table]
    F --> G[EmailService sends real-time email]
    G --> H[User enters OTP on Frontend]
    H -->|POST /api/auth/register-with-otp| I[AuthController validates OTP]
    I --> J{Is OTP valid & not expired?}
    J -- NO --> K[Return Error: Invalid OTP]
    J -- YES --> L[Save User to Database]
    L --> M[Return Success]
    M --> END((END))
```

## 6. Login Flow
```mermaid
flowchart TD
    START((START)) --> A[User enters email & password]
    A -->|POST /login| B[Spring Security Filter]
    B --> C[CustomUserDetailsService fetches User]
    C --> D{Are credentials valid?}
    D -- NO --> E[Redirect to /login?error]
    D -- YES --> F[Create Security Context Session]
    F --> G[Redirect to / Dashboard]
    G --> END((END))
```

## 7. Password Reset Flow
```mermaid
flowchart TD
    START((START)) --> A[User requests password reset]
    A -->|POST /api/auth/forgot-password| B[AuthController]
    B --> C[Generate and email OTP]
    C --> D[User enters OTP and new password]
    D -->|POST /api/auth/reset-password| E[AuthController verifies OTP]
    E --> F{Is OTP valid?}
    F -- NO --> G[Return Error]
    F -- YES --> H[Update User Password in DB]
    H --> I[Redirect to /login?reset=true]
    I --> END((END))
```

## 8. Group, Expense & Transaction Flow (Main Business Logic)
```mermaid
flowchart TD
    START((START)) --> A[User submits expense details]
    A -->|POST /api/expenses| B[ExpenseController]
    B --> C[ExpenseService validates input]
    C --> D[Calculate splits based on SplitType]
    D --> E[Save Expense & ExpenseSplits to DB]
    E --> F[DebtSimplifierService triggered]
    F --> G[Aggregate net balances for all members]
    G --> H[Run Greedy Algorithm to match Debtors with Creditors]
    H --> I[Generate minimum transaction list]
    I --> J[Return data to Frontend]
    J --> K[Update Debt Graph UI]
    K --> END((END))
```

## 9. Voting & Trip Closure Flow
```mermaid
flowchart TD
    START((START)) --> A[User initiates trip closure]
    A -->|POST /api/groups/{id}/status| B[GroupController]
    B --> C[Change status to CLOSURE_VOTING]
    C --> D[User casts vote]
    D -->|POST /api/votes| E[VoteController]
    E --> F[TripClosureService records TripVote]
    F --> G{Have all members voted YES?}
    G -- NO --> H[Wait for more votes]
    G -- YES --> I[Change GroupStatus to CLOSED]
    I --> END((END))
```

## 10. Database Entity Relationship Diagram (ERD)
```mermaid
erDiagram
    User ||--o{ GroupMember : joins
    User ||--o{ Expense : pays
    User ||--o{ TripVote : casts
    User ||--o{ OtpToken : has
    Group ||--o{ GroupMember : contains
    Group ||--o{ Expense : tracks
    Group ||--o{ TripVote : requires
    Expense ||--o{ ExpenseSplit : split_into

    User {
        Long id PK
        String name
        String email
        String password
    }
    Group {
        Long id PK
        String name
        String description
        GroupStatus status
    }
    GroupMember {
        Long id PK
        Long group_id FK
        Long user_id FK
    }
    Expense {
        Long id PK
        String description
        Double amount
        Long paid_by_id FK
        Long group_id FK
        SplitType splitType
    }
    ExpenseSplit {
        Long id PK
        Long expense_id FK
        Long user_id FK
        Double amount
    }
    TripVote {
        Long id PK
        Long group_id FK
        Long user_id FK
        Boolean approve
    }
    OtpToken {
        Long id PK
        String otp
        String email
        LocalDateTime expiryTime
    }
```

## 11. Exception & Error Handling Flow
```mermaid
flowchart TD
    START((Error Occurs)) --> A[Exception thrown in Service/Controller]
    A --> B[GlobalExceptionHandler @ControllerAdvice]
    B --> C{Exception Type?}
    C -- ValidationException --> D[Return 400 Bad Request]
    C -- ResourceNotFoundException --> E[Return 404 Not Found]
    C -- AccessDeniedException --> F[Return 403 Forbidden]
    C -- Exception --> G[Return 500 Internal Server Error]
    D & E & F & G --> H[Frontend Alert/Toast Message]
    H --> END((END))
```

## 12. Explanation of Flows
- **Application Start**: The application boots up, and unauthenticated users visiting the root URL (`/`) are presented with the modern landing page (`landing.html`).
- **User Interactions**: Users register via a 3-step OTP-verified flow, ensuring valid email addresses. Once logged in, they can create groups, add members, and log expenses.
- **Data Movement & Business Logic**: When an expense is recorded, the backend divides the amount among members. The `DebtSimplifierService` constantly runs in the background for active groups, computing the most efficient way for members to pay each other back using an algorithmic approach, minimizing total transactions.
- **Trip Closure**: Instead of instantly closing a group, users trigger a consensus phase where every member must vote to approve the trip's closure using the `TripVote` entity and `TripClosureService`.
- **Database Context**: Central entities like `Group` and `User` are linked via `GroupMember`. `Expense` items link to multiple `ExpenseSplit` records to track exactly who owes what per transaction.
