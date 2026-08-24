# 🚀 Ejemplo de Uso en Postman - Endpoint Actualizado

## 📋 **Nuevo Endpoint en HuellaController**

### **🔍 Buscar Usuario por Huella en Base de Datos**

**URL:** `POST http://localhost:8080/huella/buscar`

**Headers:**
```
Content-Type: application/json
```

**Body (raw JSON):**
```json
{
  "fingerprint": "iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFogBAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAMAUExURQ..."
}
```

### **📤 Respuestas Posibles:**

#### ✅ **Usuario Encontrado (200 OK):**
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

#### ❌ **Usuario No Encontrado (404 Not Found):**
```json
{
  "error": "No se encontró ningún usuario con esa huella dactilar",
  "timestamp": 1672531200000
}
```

#### ⚠️ **Error de Validación (400 Bad Request):**
```json
{
  "error": "La huella dactilar es requerida",
  "timestamp": 1672531200000
}
```

#### 🚨 **Error del Servidor (500 Internal Server Error):**
```json
{
  "error": "Error interno del servidor: [mensaje del error]",
  "timestamp": 1672531200000
}
```

---

## 🎯 **Configuración Paso a Paso en Postman:**

### **Paso 1: Crear la Request**
1. Abrir Postman
2. Crear nueva request
3. Configurar:
   - **Method:** `POST`
   - **URL:** `http://localhost:8080/huella/buscar`

### **Paso 2: Configurar Headers**
1. Ir a la pestaña "Headers"
2. Agregar:
   - **Key:** `Content-Type`
   - **Value:** `application/json`

### **Paso 3: Configurar Body**
1. Ir a la pestaña "Body"
2. Seleccionar `raw`
3. Cambiar tipo a `JSON`
4. Pegar el siguiente JSON:

```json
{
  "fingerprint": "TU_HUELLA_EN_BASE64_AQUI"
}
```

### **Paso 4: Configurar Tests (Opcional)**
En la pestaña "Tests", pegar este código:

```javascript
pm.test("Status code is valid", function () {
    pm.expect(pm.response.code).to.be.oneOf([200, 404, 400, 500]);
});

if (pm.response.code === 200) {
    pm.test("User found successfully", function () {
        const response = pm.response.json();
        pm.expect(response).to.have.property('id');
        pm.expect(response).to.have.property('name');
        pm.expect(response).to.have.property('matchScore');
        pm.expect(response.matchScore).to.be.at.least(40);
    });
} else {
    pm.test("Error response has error message", function () {
        const response = pm.response.json();
        pm.expect(response).to.have.property('error');
        pm.expect(response).to.have.property('timestamp');
    });
}

// Log para debugging
console.log("Response:", pm.response.json());
```

---

## 🔧 **Lógica del Sistema:**

### **¿Cómo funciona el nuevo endpoint?**

1. **Recibe la huella:** El endpoint recibe una huella dactilar en Base64
2. **Limpia el formato:** Remueve prefijos como `data:image/png;base64,` si existen
3. **Crea template:** Convierte la huella a un `FingerprintTemplate` de SourceAFIS
4. **Busca en BD:** Obtiene todos los usuarios con huella dactilar registrada
5. **Compara una por una:** Usa la lógica de SourceAFIS para comparar con cada huella
6. **Encuentra la mejor:** Devuelve el usuario con el score más alto (≥ 40)
7. **Logging:** Muestra en consola el progreso de comparación

### **Umbral de Coincidencia:**
- **Score mínimo:** 40.0 (recomendado por SourceAFIS)
- **Mejor match:** Si hay múltiples coincidencias, devuelve la de mayor score

---

## 📊 **Ejemplo Completo de Prueba:**

### **Request cURL:**
```bash
curl -X POST http://localhost:8080/huella/buscar \
  -H "Content-Type: application/json" \
  -d '{
    "fingerprint": "iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFogBAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAMAUExURQ..."
  }'
```

### **Con prefijo data URL:**
```bash
curl -X POST http://localhost:8080/huella/buscar \
  -H "Content-Type: application/json" \
  -d '{
    "fingerprint": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFogBAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAMAUExURQ..."
  }'
```

### **Test con huella vacía (para probar validación):**
```bash
curl -X POST http://localhost:8080/huella/buscar \
  -H "Content-Type: application/json" \
  -d '{
    "fingerprint": ""
  }'
```

---

## ⚡ **Consejos de Uso:**

1. **Base de datos:** Asegúrate de tener usuarios con huellas en la tabla `users`
2. **Formato flexible:** Puedes enviar Base64 con o sin prefijo `data:image/png;base64,`
3. **Logs:** Revisa la consola del servidor para ver el progreso de comparación
4. **Performance:** El tiempo de respuesta depende del número de usuarios en la BD
5. **Debugging:** Usa el endpoint con huellas conocidas para validar el funcionamiento

¡Tu endpoint está listo para buscar usuarios por huella dactilar! 🎉
