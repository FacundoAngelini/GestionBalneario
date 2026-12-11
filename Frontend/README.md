# ArenaDesk: frontend

Aplicación web de ArenaDesk en Angular 22 (componentes standalone, rutas con carga diferida) con Angular Material. La descripción general del sistema está en el `README.md` de la raíz.

## Levantar

Requiere Node.js 22 (la versión del `Dockerfile`, `node:22-alpine`), npm y el backend en `http://localhost:8080`.

```bash
npm install
npm start
```

Abre en `http://localhost:4200`. `proxy.conf.json` manda `/api` al backend. Para probar Mercado Pago hace falta una URL pública `https` (un túnel con ngrok).

La Content Security Policy y las demás cabeceras de seguridad las pone nginx (`nginx.conf`): con `npm start` no existen. Un origen externo nuevo (imágenes, fuentes o scripts) hay que sumarlo ahí y probarlo con Docker.

## Estructura

`src/app` tiene una carpeta por módulo: `auth`, `clientes`, `configuracion`, `empleados`, `galeria`, `mapa`, `pagos`, `pedidos`, `productos`, `recursos`, `reservas` y `usuarios`. Según el módulo, adentro hay:

- `data-access`: modelos, servicios y guards.
- `feature` (o `features`): pantallas.
- `ui`: componentes propios del módulo.

`core` tiene constantes, entornos, utilidades, validadores y las pantallas generales (inicio, panel y errores). `shared` tiene los componentes comunes. Los colores, espacios y tipografías salen de las variables de `src/styles.css`.

La base de las pantallas de pedidos se explica en `src/app/pedidos/README.md`.

## Tests y build

```bash
npm test
npm run build
```

Los tests usan Vitest: 458 `it` y 15 `it.each` en 88 specs (casos declarados, conteo estático al 11/12/2026). El build queda en `dist/`.
