# ⚡ Smart Bill — Shared Expense & Split Bill Web Application

A full-stack financial web application built with **Spring Boot**, **MySQL**, **Thymeleaf**, and **Vanilla JavaScript** to manage shared expenses, track group spending, simplify debt settlements using graph algorithms, and export detailed financial reports to Excel.

---

## 🚀 Key Features

### 1. 🔐 Authentication & Account Security
- **Email OTP Verification**: 6-digit one-time password sent via Google SMTP during registration and password resets.
- **Async Email Dispatch (`@Async`)**: Background email transmission prevents HTTP requests from blocking or timing out.
- **Console OTP Fallback**: Logs OTP code to the console during development/testing if external SMTP is unreachable.
- **Secure Password Hashing**: Passwords encrypted with **BCrypt**.
- **Client & Server Validation**: Confirm password checks on both frontend and backend before user creation.

### 2. 👥 Group & Member Management
- **Group Creation**: Create trip/expense groups; creator is automatically assigned as Group Admin.
- **Invite Members**: Add members seamlessly using their registered email address.
- **Admin Privileges**:
  - **Remove Members**: Group admins can remove individual members (cleans up associated closure votes).
  - **Delete Entire Group**: Cascading, foreign-key-safe deletion of expenses, splits, closure votes, and group records.

### 3. 💸 Expense Tracking & Smart Filters
- **Record Expenses**: Add shared expenses with description, amount, and dynamic "Paid By" member dropdown.
- **Financial-Grade Math**: Uses `BigDecimal` with `HALF_UP` rounding and Indian Rupee (`₹`, `en-IN`) currency formatting.
- **Compact View**: Shows the 5 most recent expenses with clean two-line summary cards.
- **Server-Side Filtering**:
  - Filter by Member ("Paid By")
  - Filter by Date Range (From & To)
  - Search keyword in description (case-insensitive)

### 4. 📊 Debt Simplification & Visual Settlement Graph
- **Debt Resolution Algorithm**: Minimizes the total number of cash transactions needed to balance all accounts.
- **Interactive Settlement Graph**: Directed graph rendered via **Vis-network** showing exactly who owes whom and the exact amount.
- **Real-Time Settlement Status**: Instantly shows "All settled up!" when no outstanding debts remain.

### 5. 📥 Excel Export (Apache POI)
- **One-Click Download**: Export all or filtered expenses to a formatted `.xlsx` workbook.
- **Professional Formatting**: Bold frozen header row, auto-fitted columns, numeric currency formatting (`#,##0.00`), and automated `SUM` formula total row.
- **Formula Injection Guard**: Automatically sanitizes spreadsheet cells against CSV/Excel formula injection vulnerabilities (`=`, `+`, `-`, `@`).

### 6. 🗳️ Democratic Trip Closure & Email Summaries
- **Closure Voting**: Group members vote to close the trip once all debts are cleared.
- **Unanimous Consensus**: Trip marks as settled only when 100% of group members approve.
- **Automated Settlement Email**: Sends a styled HTML closing report to all group members upon final consensus.

---

## 🛠️ Tech Stack

| Layer | Technologies |
|---|---|
| **Backend** | Spring Boot 4.1.0, Java 21+, Spring Data JPA, Spring Security, Hibernate |
| **Database** | MySQL (`splitbill_db`) |
| **Email Service** | Spring Mail (`JavaMailSender`), Jakarta Mail, Gmail SMTP |
| **Report Generation** | Apache POI (`poi-ooxml 5.3.0`) |
| **Frontend** | HTML5, Modern CSS3 (CSS Variables, Responsive Design), Vanilla JavaScript |
| **Visualization** | Vis-network (interactive canvas graph) |
| **Testing** | JUnit 5, Mockito, Spring Boot Starter Test (28 comprehensive test cases) |

---

## 📂 Project Structure

```
Smart-Bill-App/
├── src/
│   ├── main/
│   │   ├── java/com/smartbillapp/
│   │   │   ├── config/          # Spring Security & App configuration
│   │   │   ├── controller/      # REST API & Web Page Controllers
│   │   │   ├── dto/             # Data Transfer Objects
│   │   │   ├── exception/       # Custom Exception Handlers
│   │   │   ├── model/           # JPA Entities (User, Group, Expense, Split, Vote)
│   │   │   ├── repository/      # Spring Data JPA Repositories
│   │   │   ├── security/        # Custom UserDetailsService & Security Evaluators
│   │   │   ├── service/         # Business logic (Expenses, DebtSimplifier, Email)
│   │   │   └── util/            # ExcelExporter, MoneyUtils
│   │   └── resources/
│   │       ├── static/          # CSS themes, Vanilla JS modules, Images
│   │       ├── templates/       # Thymeleaf HTML Templates
│   │       └── application.properties
│   └── test/java/com/smartbillapp/  # Unit & Integration test suites
├── pom.xml
└── README.md
```

---

## ⚙️ Getting Started

### Prerequisites
- **Java Development Kit (JDK)**: Version 21 or later
- **MySQL Server**: Running on port `3306`
- **Maven**: (or use the included `./mvnw` wrapper)

### Database Setup
Create a MySQL database:
```sql
CREATE DATABASE splitbill_db;
```

### Application Configuration
Open `src/main/resources/application.properties` and verify your credentials:

```properties
# Server
server.port=8081

# MySQL Database
spring.datasource.url=jdbc:mysql://localhost:3306/splitbill_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
spring.datasource.username=root
spring.datasource.password=YOUR_MYSQL_PASSWORD

# Mail (Gmail SMTP)
spring.mail.host=smtp.gmail.com
spring.mail.port=465
spring.mail.username=YOUR_GMAIL_ADDRESS
spring.mail.password=YOUR_16_CHAR_GMAIL_APP_PASSWORD
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.ssl.enable=true
spring.mail.properties.mail.smtp.connectiontimeout=10000
spring.mail.properties.mail.smtp.timeout=10000
```

> **Note**: For Gmail, use an [App Password](https://myaccount.google.com/apppasswords) (16 letters, enter without spaces), not your regular account password. The application connects via secure SSL (port 465) with automatic fallback to STARTTLS (port 587).

---

## 🏃 Running the Application

1. **Clone the repository:**
   ```bash
   git clone https://github.com/YOUR_USERNAME/Smart-Bill-App.git
   cd Smart-Bill-App
   ```

2. **Compile the application:**
   ```bash
   ./mvnw clean compile
   ```

3. **Run the test suite:**
   ```bash
   ./mvnw test
   ```

4. **Start the application:**
   ```bash
   ./mvnw spring-boot:run
   ```

5. **Open your browser:**
   Navigate to [http://localhost:8081](http://localhost:8081).

---

## 🧪 Testing

The application includes an extensive test suite with **28 tests**:
- **`ExcelExporterContentTest`**: Validates workbook cell types, total sum formulas, formatting, and formula injection security.
- **`DebtSimplifierServiceTest`**: Tests bipartite debt resolution, 2-member and 3-member splits, and cyclic debt resolution.
- **`TripClosureServiceExtendedTest`**: Validates voting transitions, consensus rules, and voting status DTOs.
- **`ExpenseExportSecurityTest`**: Ensures non-members receive `403 Forbidden` on unauthorized export attempts.

---

## 🔒 Security Highlights
- **Role & Group Authorization**: Custom `@GroupSecurityEvaluator` verifies user membership before rendering or mutating group data.
- **Session Management**: Custom cookie session handling (`SMARTBILL_JSESSIONID`).
- **SQL & Injection Defense**: JPA parameterized queries and Specifications to eliminate SQL injection vulnerabilities.
- **Spreadsheet Security**: Input neutralization for formula injection in exported `.xlsx` documents.

---

## 📄 License
This project is open-source and available under the [MIT License](LICENSE).
