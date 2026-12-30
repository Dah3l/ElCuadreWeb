# El Cuadre — Android nativo offline

App Android (Kotlin + Jetpack Compose + Room) para puntos de venta, principalmente de comida.
Todo se guarda en el teléfono, sin internet ni cuentas.

## Bloque 1 incluido

- Empleados con PIN: cada venta, gasto, movimiento de stock y cierre queda a nombre del empleado del turno.
- Turnos: abrir con fondo CUP/USD, un solo turno abierto, cierre con efectivo esperado vs contado, diferencia y resumen compartible por WhatsApp. El cambio de turno es cerrar uno y abrir el siguiente con su PIN.
- Inventario: productos con categoría, unidad, costo, precio, stock y aviso de stock bajo; entradas y ajustes registrados.
- Ventas: carrito rápido, efectivo/transferencia, CUP/USD, descuenta inventario, precio y costo congelados al vender.
- Gastos por turno, efectivo/transferencia, CUP/USD.
- Hoy: ventas, ganancia, efectivo vs transferencia, stock bajo y últimas ventas.

## Confirmaciones y dueños

- Diálogo de confirmación con resumen antes de cobrar, guardar gasto, abrir/cerrar turno, compartir cierre, entradas/ajustes de stock, crear/editar/retirar producto, crear/retirar empleados, cambiar roles y salir. El carrito (+/−) no confirma porque aún no mueve dinero; la confirmación va al cobrar.
- Ajustes solo aparece en la vista de un dueño; un dependiente no ve la pestaña.
- Puede haber más de un dueño: al añadir empleado se elige Dependiente o Dueño, y un dueño puede promover a otro empleado o pasarlo a dependiente. No se puede retirar ni degradar al último dueño.

Pendiente bloque siguiente: fiados, reportes día/semana/mes, respaldo exportable, conteo por denominaciones.

## Compilar

No hay `gradlew` en el repo. En GitHub Actions se instala Gradle 8.9 y se ejecuta, desde esta carpeta `android/`:

```bash
gradle :app:assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Workflow para pegar a mano (una sola vez)

La API no permite crear archivos de workflow. En GitHub: Actions → New workflow → set up a workflow yourself,
nombre `android.yml`, pega esto y Commit a main:

```yaml
name: Android
on:
  workflow_dispatch:
  push:
    paths:
      - 'android/**'
      - '.github/workflows/android.yml'
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'
      - name: Build debug APK
        working-directory: android
        run: gradle :app:assembleDebug --stacktrace
      - uses: actions/upload-artifact@v4
        with:
          name: elcuadre-apk
          path: android/app/build/outputs/apk/debug/app-debug.apk
```

Luego Actions → Android → Run workflow. El artefacto `elcuadre-apk` trae el APK para probar en el teléfono.
