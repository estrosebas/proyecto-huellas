# Comparador de Huellas Dactilares

Este proyecto es una API REST para comparar huellas dactilares utilizando la librería SourceAFIS.

## Funcionalidades

### 1. Comparación de dos huellas (Endpoint existente)
- **URL**: `POST /huella/comparar`
- **Descripción**: Compara dos huellas dactilares y devuelve si coinciden
- **Body**: 
```json
{
  "base64_1": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAA...",
  "base64_2": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAA..."
}
```

### 2. Búsqueda de usuario por huella (Nuevo endpoint)
- **URL**: `POST /api/huella/buscar`
- **Descripción**: Busca un usuario en la base de datos comparando su huella con todas las huellas registradas
- **Body**:
```json
{
  "fingerprint": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAA..."
}
```
- **Respuesta exitosa**:
```json
{
  "id": 1,
  "name": "Juan",
  "surname": "Pérez",
  "email": "juan.perez@email.com",
  "nroDocument": "12345678",
  "phoneNumber": "987654321",
  "matchScore": 85.5
}
```
- **Respuesta sin coincidencia**:
```json
{
  "error": "No se encontró ningún usuario con esa huella dactilar",
  "timestamp": 1672531200000
}
```

### 3. Información del servicio
- **URL**: `GET /api/huella/info`
- **Descripción**: Obtiene información sobre el servicio de huellas
- **Respuesta**:
```json
{
  "nombre": "Servicio de Búsqueda por Huella Dactilar",
  "descripcion": "Permite buscar usuarios registrados mediante su huella dactilar",
  "totalUsuariosConHuella": 25,
  "umbralCoincidencia": 40.0
}
```

## Configuración

### Base de Datos
El proyecto está configurado para MySQL. Asegúrate de tener:
- MySQL ejecutándose en `localhost:3306`
- Base de datos llamada `conmercio-filin`
- Usuario: `root` (sin contraseña)

### Estructura de la tabla users
```sql
CREATE TABLE users (
    id bigint(20) PRIMARY KEY AUTO_INCREMENT,
    name varchar(255),
    surname varchar(255),
    email varchar(255),
    nro_document varchar(8),
    phone_number varchar(9),
    password varchar(255),
    role enum('1', '2'),
    password_changed timestamp,
    password_reset_send_at timestamp,
    generate_coupons tinyint(1),
    allow_code_requests tinyint(1),
    remember_token varchar(100),
    created_at timestamp,
    updated_at timestamp,
    deleted_at timestamp,
    fingerprint varchar(500)
);
```

## Instalación y Ejecución

1. Clona el repositorio
2. Asegúrate de tener Java 21 instalado
3. Configura la base de datos MySQL
4. Ejecuta el proyecto:
```bash
./gradlew bootRun
```

## Uso

### Preparar datos de prueba
1. Inserta usuarios en la base de datos con huellas dactilares
2. Las huellas deben estar en formato Base64
3. Usa el archivo `src/main/resources/data-example.sql` como referencia

### Probar la API
1. Usa Postman, curl, o cualquier cliente HTTP
2. Envía una huella dactilar al endpoint `/api/huella/buscar`
3. El sistema comparará la huella con todas las registradas en la base de datos
4. Si encuentra una coincidencia (score >= 40), devuelve los datos del usuario

## Algoritmo de Comparación

- **Librería**: SourceAFIS 3.18.1
- **Umbral de coincidencia**: 40.0 (recomendado por SourceAFIS)
- **DPI recomendado**: 500 para imágenes de huellas
- **Lógica**: El sistema compara la huella enviada con todas las huellas en la base de datos y devuelve el usuario con el score más alto si supera el umbral

## Códigos de Error

- `400 Bad Request`: Huella dactilar no proporcionada o inválida
- `404 Not Found`: No se encontró coincidencia con ninguna huella
- `500 Internal Server Error`: Error interno del servidor

## Dependencias Principales

- Spring Boot 3.5.3
- Spring Data JPA
- MySQL Connector
- SourceAFIS 3.18.1
- Java 21
