# SDK Huellero

Servicio Spring Boot para buscar un usuario mediante una huella dactilar.

## Requisitos

- Java 21
- MariaDB

## Configuración

La aplicación toma la conexión desde variables de entorno:

- `DB_URL` (por defecto `jdbc:mariadb://localhost:3306/comercio_filin`)
- `DB_USERNAME` (por defecto `comercio_filin`)
- `DB_PASSWORD` (obligatoria fuera de pruebas)
- `SERVER_PORT` (por defecto `8086`)

## Ejecutar

```powershell
.\gradlew.bat bootRun
```

## API

`POST /api/huella/buscar`

```json
{
  "fingerprint": "BASE64_DE_LA_HUELLA"
}
```

La imagen puede enviarse como Base64 puro o como data URL. Si existe una coincidencia, el servicio devuelve los datos públicos del usuario y `matchScore`; devuelve `404` cuando no hay coincidencia y `400` cuando la huella no es válida.

## Pruebas

```powershell
.\gradlew.bat test
```
