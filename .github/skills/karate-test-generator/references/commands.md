# Comandos PowerShell para el skill

## Crear todos los directorios de una vez

```powershell
$base = "c:\Workspace\automation-functional-performance\src\test\java"
$folderName = "<folderName>"   # ej: users, orders, payments

$dirs = @(
  "$base\integration\features\$folderName\functional\request",
  "$base\integration\features\$folderName\functional\data\create${folderName}s",
  "$base\integration\features\$folderName\functional\feature",
  "$base\integration\features\$folderName\performance\data\create${folderName}s",
  "$base\integration\features\$folderName\performance\feature",
  "$base\simulations\$folderName"
)
foreach ($d in $dirs) { New-Item -ItemType Directory -Force -Path $d | Out-Null }
Write-Host "Directorios creados para: $folderName"
```

## Ejecutar pruebas funcionales (por tag)

```bash
mvn test -Dkarate.env=qa -Dkarate.options="--tags @<folderName>Services"
```

## Ejecutar todas las pruebas funcionales

```bash
mvn test -Dkarate.env=qa
```

## Ejecutar simulación Gatling

```bash
mvn gatling:test -Dgatling.simulationClass=simulations.<folderName>.<Action>Simulation
```

## Generar reporte Allure

```bash
allure generate target/allure-results --clean -o allure-report
allure open allure-report
```

## Convenciones de nombres en este proyecto

| Input del curl | Resultado |
|---------------|-----------|
| URL: `.../users` | `folderName = users` |
| URL: `.../account-balance` | `folderName = accountBalance` |
| POST + folderName | `Action = create`, clase = `CreateUsersSimulation` |
| GET + folderName | `Action = query`, clase = `QueryUsersSimulation` |
| PUT + folderName | `Action = update`, clase = `UpdateUsersSimulation` |
| DELETE + folderName | `Action = delete`, clase = `DeleteUsersSimulation` |

## Estructura de archivos env

Ruta: `src/test/java/integration/env/`

| Archivo | Ambiente |
|---------|----------|
| `env_dev.json` | Desarrollo |
| `env_qa.json` | QA (default) |
| `env_performance.json` | Perf / Gatling |
| `env_prod.json` | Producción |

Siempre agregar `urlXxx` en **todos** los archivos de ambiente, aunque el valor sea el mismo.
