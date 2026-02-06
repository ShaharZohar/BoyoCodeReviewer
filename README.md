# BoyoCodeReviewer

A Kotlin-based CLI tool for automated code review of Java/Kotlin Android projects.

## Features

- 🔍 **Rule-Based Code Analysis** - Configurable rules for code coverage, complexity, naming conventions, etc.
- 📊 **Multiple Output Formats** - Console (with colors), JSON, and Markdown output
- ⚙️ **Flexible Configuration** - YAML-based configuration with preset profiles
- 🎯 **Built for Android** - Rules tailored for Android/Kotlin development patterns

## Quick Start

### Build

```bash
./gradlew shadowJar
```

This creates `build/libs/boyo-code-reviewer.jar`.

### Initialize Configuration

```bash
java -jar boyo-code-reviewer.jar init
# or with preset
java -jar boyo-code-reviewer.jar init --preset library
```

This creates `.boyocodereview.yml` in your project root.

### Run Review

```bash
# Review current directory
java -jar boyo-code-reviewer.jar review

# Review specific path
java -jar boyo-code-reviewer.jar review ./app

# Review with specific rules
java -jar boyo-code-reviewer.jar review -r coverage.minimum,security.hardcoded-secrets

# JSON output for CI/CD
java -jar boyo-code-reviewer.jar review -o json

# Fail on warnings (not just errors)
java -jar boyo-code-reviewer.jar review --fail-on warning
```

### List Available Rules

```bash
java -jar boyo-code-reviewer.jar rules list
java -jar boyo-code-reviewer.jar rules list --verbose
java -jar boyo-code-reviewer.jar rules info coverage.minimum
```

## Available Rules

| Rule ID | Category | Description | Default Severity |
|---------|----------|-------------|------------------|
| `coverage.minimum` | Coverage | Ensures code has sufficient test coverage | ERROR |
| `complexity.method-length` | Complexity | Limits method length for readability | WARNING |
| `naming.convention` | Naming | Enforces PascalCase/camelCase conventions | WARNING |
| `security.hardcoded-secrets` | Security | Detects hardcoded API keys and passwords | ERROR |
| `style.todo-comments` | Style | Finds TODO/FIXME comments | INFO |
| `style.empty-blocks` | Style | Detects empty catch/if/else blocks | WARNING |

## Configuration

Create `.boyocodereview.yml` in your project root:

```yaml
version: 1

# Fail on error, warning, or info
failOn: error

output:
  format: console
  colors: true
  verbose: false

rules:
  coverage.minimum:
    enabled: true
    threshold: 70.0
  
  complexity.method-length:
    enabled: true
    maxLines: 50
    excludeComments: true
  
  naming.convention:
    enabled: true
    checkClasses: true
    checkFunctions: true
    checkConstants: true
  
  security.hardcoded-secrets:
    enabled: true
    minLength: 8
  
  style.todo-comments:
    enabled: true
    severity: info
    markers:
      - TODO
      - FIXME
      - HACK
  
  style.empty-blocks:
    enabled: true
    allowEmptyCatch: false
```

## Configuration Presets

- **android** - Standard configuration for Android apps (default)
- **library** - Stricter settings for libraries (80% coverage, stricter naming)
- **minimal** - Only essential security rules

```bash
java -jar boyo-code-reviewer.jar init --preset library
```

## Exit Codes

- `0` - Review passed (no issues at or above fail severity)
- `1` - Review failed (issues found at or above fail severity)

## Example Output

```
╭─────────────────────────────────────────────────────────╮
│           BoyoCodeReviewer v1.0.0                       │
│        Code Review for Android Projects                 │
╰─────────────────────────────────────────────────────────╯

📁 Analyzing: /home/user/MyApp/app
⚙️  Config: .boyocodereview.yml
🔍 Rules: 6 enabled

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

❌ ERROR [security.hardcoded-secrets]
   Potential hardcoded secret detected
   📄 UserRepository.kt:7

   💡 Move secrets to local.properties or BuildConfig

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

📊 Summary
   ├─ Files analyzed: 3
   ├─ Lines of code:  150
   ├─ Rules executed: 6
   ├─ Errors:   1
   ├─ Warnings: 2
   └─ Info:     1

   Completed in 0.23s

❌ Review FAILED (1 error(s) found)
```

## Project Structure

```
boyo-code-reviewer/
├── build.gradle.kts
├── settings.gradle.kts
└── src/main/kotlin/io/github/boyocodereview/
    ├── cli/
    │   ├── Main.kt                    # Entry point
    │   ├── commands/
    │   │   ├── ReviewCommand.kt       # Main review command
    │   │   ├── InitCommand.kt         # Config initialization
    │   │   └── RulesCommand.kt        # List/inspect rules
    │   └── output/
    │       └── ConsoleOutput.kt       # Colored console output
    └── core/
        ├── config/
        │   ├── ReviewConfig.kt        # Config data model
        │   └── ConfigLoader.kt        # YAML parser
        ├── engine/
        │   ├── ReviewEngine.kt        # Review orchestration
        │   └── ProjectScanner.kt      # File discovery
        ├── models/
        │   ├── Severity.kt            # ERROR/WARNING/INFO
        │   ├── RuleViolation.kt       # Violation details
        │   ├── SourceFile.kt          # File abstraction
        │   └── ReviewResult.kt        # Final results
        └── rules/
            ├── Rule.kt                # Rule interface
            ├── RuleRegistry.kt        # Rule discovery
            ├── CodeCoverageRule.kt
            ├── MethodLengthRule.kt
            ├── NamingConventionRule.kt
            ├── HardcodedSecretsRule.kt
            ├── TodoRule.kt
            └── EmptyBlockRule.kt
```

## Development

### Adding a New Rule

1. Create a new class implementing `Rule` interface:

```kotlin
class MyRule : Rule {
    override val id = "category.my-rule"
    override val name = "My Rule"
    override val description = "Description of what this rule checks"
    override val defaultSeverity = Severity.WARNING
    override val category = Category.STYLE
    
    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val violations = mutableListOf<RuleViolation>()
        
        for (file in context.sourceFiles) {
            // Check the file and add violations
        }
        
        return violations
    }
}
```

2. Register in `Main.kt`:

```kotlin
RuleRegistry.register(MyRule())
```

### Building for Distribution

```bash
./gradlew dist
```

Creates `build/dist/` with:
- `boyo-code-reviewer.jar`
- `boyo-review` (Unix script)
- `boyo-review.bat` (Windows script)

## License

MIT License

## Author

**Shahar Zohar** - Senior Full Stack Developer
- GitHub: [@ShaharZohar](https://github.com/ShaharZohar)
- LinkedIn: [shahar-zohar-b8096649](https://linkedin.com/in/shahar-zohar-b8096649)
