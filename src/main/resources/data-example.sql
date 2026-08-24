-- Script SQL para insertar usuarios de prueba
-- Ejecutar este script en tu base de datos MySQL 'conmercio-filin'

-- Asegúrate de que la tabla users exista con la estructura correcta
-- Si no existe, se creará automáticamente con JPA cuando ejecutes la aplicación

-- Ejemplo de usuarios de prueba con huellas reales en Base64
INSERT INTO users (name, surname, email, nro_document, phone_number, password, role, generate_coupons, allow_code_requests, created_at, updated_at, fingerprint) 
VALUES 
('Juan', 'Pérez', 'juan.perez@email.com', '12345678', '987654321', '$2a$10$encrypted_password', '1', 1, 1, NOW(), NOW(), 'iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFogBAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAMAUExURQ'),
('María', 'García', 'maria.garcia@email.com', '87654321', '123456789', '$2a$10$encrypted_password', '1', 1, 1, NOW(), NOW(), 'iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFogBAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAMAUExURQ'),
('Carlos', 'López', 'carlos.lopez@email.com', '11223344', '555666777', '$2a$10$encrypted_password', '2', 0, 0, NOW(), NOW(), 'iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFogBAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAMAUExURQ');

-- Nota: Los valores Base64 mostrados son ejemplos truncados
-- Para usar huellas reales:
-- 1. Capturar una huella dactilar con un lector/sensor
-- 2. Convertir la imagen a formato PNG (recomendado: 500 DPI)
-- 3. Codificar la imagen en Base64
-- 4. Guardar esa cadena Base64 completa en el campo fingerprint

-- IMPORTANTE: Para usar con la API, puedes enviar el Base64 con o sin prefijo:
-- Opción 1 (Recomendada): Solo Base64
-- "fingerprint": "iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFog..."
-- 
-- Opción 2: Con prefijo data URL
-- "fingerprint": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAfQAAAImCAMAAACSFog..."

-- Consulta para verificar los usuarios insertados
-- SELECT id, name, surname, email, nro_document, fingerprint IS NOT NULL as has_fingerprint FROM users;
