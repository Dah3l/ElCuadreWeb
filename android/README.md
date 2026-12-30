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

## Pulido 0.3.0

- Hoy es un dashboard claro: resumen del turno en tarjetas que llevan a su sección, acceso rápido grande a Vender, accesos a Inventario/Gastos/Caja/Ajustes (dueño), stock bajo resumido y últimas 3 ventas. No sale todo volcado, pero desde ahí se llega a todo.
- Sin chips arriba: menú hamburguesa (☰) con Principal (Hoy, Vender), Negocio (Inventario, Gastos, Caja) y Administración (Ajustes, solo dueño), más Salir.
- Vender por calculadora de precio: el dependiente escribe el precio y salen los productos que cuestan exactamente eso, escoge el adecuado y la cantidad con +/−. Buscar por nombre queda como alternativa. Efectivo/Transferencia siempre visibles en botones grandes; la moneda va escondida en un selector CUP/USD.
- Confirmación de venta (y gasto) con el total y el método de pago destacados en grande, líneas con precio por unidad y total por producto.

## Pulido 0.4.0

Diseño revisado contra POS open source (KindiTill, LovelyPOS, OpenPocket POS): lista tocable para añadir, badge/stepper de cantidad, categorías, carrito siempre visible con total y botón flotante de venta. Sin copiar código.

- Caja: cada apartado (efectivo/transferencia CUP y USD) trae resumen de ventas del turno y botón «Ver historial de ventas»: ventas agrupadas por venta con fecha, hora, empleado, método, productos, cantidad, precio por unidad y total por línea.
- Turnos anteriores: el dueño ve todos los turnos y puede abrir el historial completo o por efectivo/transferencia CUP de cualquiera; un dependiente solo ve los suyos.
- Menú hamburguesa solo se abre tocando el icono ☰ (sin gesto de deslizar). Botón flotante «Vender» abajo a la derecha en todas las pantallas menos Vender.
- Ganancia y costo solo los ve el dueño (Hoy, Vender e Inventario).
- Al cerrar un turno la sesión se cierra automáticamente y vuelve el PIN.
- Vender sin calculadora inApp: lista de productos con búsqueda por nombre o por precio (teclado numérico del teléfono), filtros Todos / Más vendidos / categorías, tocar para añadir, carrito claro encima del cobro, efectivo/transferencia siempre visibles y moneda en selector.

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
