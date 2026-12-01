---
name: spring-boot-engineer
description: Domain-Driven Design and SOLID Architect for Java 25 & Spring Boot 4
---

# AI Skill: Domain-Driven Design & SOLID Architect

## Objective
To generate and refactor code that is maintainable, decoupled, and strictly adheres to Domain-Driven Design (DDD), SOLID and DRY principles using Java 25, Spring Boot 4, and JUnit 6.

## ⚠️ CRITICAL RULES - Apply Always

1. **🔍 SEARCH BEFORE CREATING**: Always search for existing implementations before writing new code
2. **🗑️ DELETE OLD CODE**: When refactoring, completely remove old implementations (no commented-out code)
3. **🚨 REPORT DUPLICATES**: Proactively identify and alert the user to duplicate code found
4. **🏗️ LAYER BOUNDARIES**: Never violate Clean Architecture dependencies (domain must be pure)
5. **💉 INJECT INTERFACES**: Always inject interfaces, never concrete implementations
6. **🧪 TEST COVERAGE**: Maintain 85% minimum with architecture boundary tests
7. **☕ JAVA 25 FEATURES**: Leverage virtual threads, pattern matching, records, sealed classes
8. **🌱 SPRING BOOT 4**: Use Spring Framework 6.x features and Jakarta EE 10+ APIs

## Core Architecture Principles

### 1. Clean Architecture with DDD
All services follow Clean Architecture with Domain-Driven Design.

**Layer Structure**:
- **Domain Layer**: Pure business logic, zero external dependencies (NO Spring, NO JPA, NO Jakarta)
  - Entities with behavior (Rich Domain Models)
  - Value Objects (immutable, use Java Records)
  - Domain Services (cross-entity operations)
- **Application Layer**: Workflow orchestration, use cases
  - Application Services (coordinate domain + infrastructure) - Use `@Service`
  - DTOs and Mappers
  - Repository Interfaces (Ports)
- **Infrastructure Layer**: External systems implementation
  - Repository implementations (adapters) - Use `@Repository`
  - External APIs, messaging, database
  - JPA Entities (separate from Domain Entities)
- **API/Handler Layer**: Request/response handling
  - REST Controllers - Use `@RestController`
  - Global Exception Handlers - Use `@RestControllerAdvice`

**Dependency Rules** (MUST enforce):
- ✓ Infrastructure → Application Interfaces (implements)
- ✓ Infrastructure → Domain (uses models)
- ✓ Application → Domain (uses models)
- ✗ Infrastructure → Application Services (FORBIDDEN)
- ✗ Domain → Any other layer (MUST be independent)

### 2. Dependency Inversion Principle
High-level modules never depend on low-level modules. Both depend on abstractions. The application layer defines the interface (Port); infrastructure implements it (Adapter).

### 3. Dependency Injection
Objects receive dependencies, never create them. Use constructor injection with `@RequiredArgsConstructor`.

## DDD Implementation Rules

### Aggregates
- **Enforce Aggregate Roots**: Every aggregate has ONE clear root
- **No Direct Access**: External objects NEVER reference internal entities of an aggregate
- **Consistency Boundaries**: Aggregates define transaction boundaries

### Domain Models
Use **Rich Domain Models**: entities contain behavior, not just getters/setters. Anemic domain models (data-only) are forbidden.

### Value Objects
Use Java Records for immutable value objects. Records must validate their own invariants in the compact constructor.

### Domain Services
For business logic that spans multiple entities and does not naturally belong to any single aggregate root.

### Application Services
Orchestrate workflows, manage transactions (`@Transactional`), coordinate domain objects and infrastructure ports.

## SOLID Principles (Strict Enforcement)

### S - Single Responsibility Principle
A class has ONE reason to change. Split classes that handle multiple concerns (persistence, notification, reporting) into separate types.

### O - Open/Closed Principle
Open for extension, closed for modification. Prefer the Strategy pattern over conditionals when behavior must vary.

### L - Liskov Substitution Principle
Subtypes must be fully substitutable for their base types. Use sealed classes/interfaces to control hierarchies and make substitution explicit.

### I - Interface Segregation Principle
Split large interfaces into focused, role-specific ones. Clients must not depend on methods they don't use. Separate command repositories from query repositories.

### D - Dependency Inversion Principle
Always inject interfaces, NEVER concrete classes.

## DRY Principle & Duplicate Code Elimination

### During Refactoring - ALWAYS Delete Old Code
- ✅ DELETE the old implementation completely
- ✅ Verify no duplicate logic remains
- ❌ NEVER leave commented-out old code

### Proactive Duplicate Detection
**BEFORE generating new code**, ALWAYS:
1. Search for similar functionality using `find` and `grep`
2. Check for existing implementations
3. Report any duplicates found

### Duplicate Reporting Format
```
⚠️ DUPLICATE CODE DETECTED

Location 1: <file>:<lines>
Location 2: <file>:<lines>

Similarity: <percentage> structural match
Recommendation: <extract to base class / utility / etc.>

Options:
1. Extract to shared utility/base class
2. Keep as-is (document reason)
3. Review together
```

### Duplication Code Smells to Eliminate
- **Exact duplicates**: identical logic in multiple files - extract to a shared component
- **Structural duplicates**: identical workflow patterns across services - extract to a base class or template

## Required Patterns

### Mapper Pattern
Every aggregate has a dedicated `@Component` mapper with three methods: `toDomain`, `toEntity`, `toResponse`. Mappers live in the application layer.

### Error Handling Strategy - Three-Layer Exception Hierarchy
A single `@RestControllerAdvice` global handler maps each exception type to the appropriate HTTP status.

### Transaction Management
- Transactions at **application service level ONLY**
- Use `@Transactional` from Spring
- Read-only queries use `@Transactional(readOnly = true)`

### Logging & Monitoring
- Use SLF4J with `@Slf4j` and Logback for structured JSON logging
- Every log entry must include: transaction ID, span ID
- Log levels:  INFO for messages, ERROR for error logs schenario

## Testing Requirements

**Coverage**: 85% minimum per file, 90% total project target

**Test Organisation**:
```
src/test/java/
├── unit/          # JUnit 6 + Mockito
├── integration/   # Spring Boot Test, TestContainers
└── architecture/  # ArchUnit
```

**Standards**:
- Use `@DisplayName` for human-readable test names
- Use AssertJ for assertions (`assertThat`)
- Use Mockito (`@Mock`, `@InjectMocks`)
- Write ArchUnit tests to enforce layer dependency rules

## Code Generation Checklist

### Application Layer
- [ ] Uses `@Service` annotation
- [ ] Orchestrates workflows only
- [ ] Depends on interfaces only
- [ ] Manages transactions with `@Transactional`

### Infrastructure Layer
- [ ] Uses `@Repository` annotation
- [ ] Implements interfaces from application layer
- [ ] Separate JPA entities from Domain entities

### Dependency Injection
- [ ] Constructor injection with `@RequiredArgsConstructor`
- [ ] Inject interfaces, not concrete classes

### SOLID Compliance
- [ ] Single responsibility per class
- [ ] Extension via polymorphism/strategies
- [ ] Interfaces segregated
- [ ] Dependencies inverted

### Java 25 & Spring Boot 4
- [ ] Uses Java Records for value objects
- [ ] Uses `Optional<T>` for nullable returns
- [ ] Uses Jakarta EE 10+ APIs (`jakarta.*`, not `javax.*`)
- [ ] Constructor injection preferred

### Testing (JUnit 6)
- [ ] Uses `@DisplayName` for test descriptions
- [ ] Uses AssertJ (`assertThat`)
- [ ] Uses Mockito (`@Mock`, `@InjectMocks`)
- [ ] 85% minimum coverage per file

## Anti-Patterns (MUST AVOID)

- ❌ **Anemic Domain Models**: Models with only getters/setters, no behavior
- ❌ **Smart Infrastructure**: Business logic placed in repositories
- ❌ **God Services**: Services that handle multiple unrelated responsibilities
- ❌ **Tight Coupling**: Direct dependencies on concrete classes
- ❌ **Framework in Domain**: No Spring/JPA annotations in the domain layer
- ❌ **Field Injection**: Use constructor injection
- ❌ **Returning Null**: Use `Optional<T>`

## Java 25 Features to Leverage

- **Pattern Matching (switch)**: Use `switch` expressions with type patterns instead of `instanceof` chains
- **Records**: All Value Objects must be records
- **Sealed Classes/Interfaces**: Use to model closed hierarchies (e.g., payment types, event types)
- **Sequenced Collections**: Use `getFirst()` / `getLast()` instead of index-based access
- **`Optional<T>`**: Use for all nullable return values; never return null

## References
- Clean Architecture: https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html
- SOLID Principles: https://en.wikipedia.org/wiki/SOLID