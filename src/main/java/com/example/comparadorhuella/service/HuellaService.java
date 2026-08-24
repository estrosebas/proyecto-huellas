package com.example.comparadorhuella.service;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.comparadorhuella.cache.FingerprintCacheService;
import com.example.comparadorhuella.dto.UserWithRole;
import com.example.comparadorhuella.dto.UsuarioEncontradoResponse;
import com.example.comparadorhuella.entity.User;
import com.example.comparadorhuella.repository.UserRepository;
import com.machinezoo.sourceafis.FingerprintImage;
import com.machinezoo.sourceafis.FingerprintImageOptions;
import com.machinezoo.sourceafis.FingerprintMatcher;
import com.machinezoo.sourceafis.FingerprintTemplate;

@Service
public class HuellaService {
    
    private static final double UMBRAL_COINCIDENCIA = 30.0; // Umbral sugerido por SourceAFIS
    
    @Autowired
    private UserRepository userRepository;
    
    /**
     * VERSIÓN OPTIMIZADA: Busca un usuario por su huella dactilar usando caché de templates
     * Esta versión es MUCHO más rápida porque no necesita procesar Base64 a templates en cada búsqueda
     * @param fingerprintBase64 Huella dactilar en formato Base64
     * @param cacheService Servicio de caché con templates pre-procesados
     * @return Usuario encontrado con el score de coincidencia, o null si no hay coincidencia
     */
    public Optional<UsuarioEncontradoResponse> buscarUsuarioPorHuellaOptimizado(String fingerprintBase64, FingerprintCacheService cacheService) {
        try {
            // Crear template de la huella de búsqueda (solo esta necesita procesarse)
            FingerprintTemplate templateBusqueda = crearTemplateDesdeBase64(fingerprintBase64);
            FingerprintMatcher matcher = new FingerprintMatcher(templateBusqueda);
            
            double mejorScore = 0.0;
            UserWithRole usuarioEncontrado = null;
            
            // ⚡ OPTIMIZACIÓN: Comparar con templates pre-procesados del caché
            // Esto evita procesar Base64 -> Template en cada comparación
            for (Map.Entry<Long, FingerprintTemplate> entry : cacheService.getAllTemplates().entrySet()) {
                try {
                    Long userId = entry.getKey();
                    FingerprintTemplate templateUsuario = entry.getValue();
                    
                    // Comparación directa de templates (súper rápido)
                    double score = matcher.match(templateUsuario);
                    
                    // Si el score es mayor al umbral y es el mejor hasta ahora
                    if (score >= UMBRAL_COINCIDENCIA && score > mejorScore) {
                        mejorScore = score;
                        usuarioEncontrado = cacheService.getUserWithRole(userId);
                    }
                } catch (Exception e) {
                    // Log del error pero continúa con el siguiente usuario
                    System.err.println("Error al comparar con usuario ID " + entry.getKey() + ": " + e.getMessage());
                }
            }
            
            // Si se encontró una coincidencia
            if (usuarioEncontrado != null) {
                // Ya tenemos la información del rol del caché
                UsuarioEncontradoResponse response = new UsuarioEncontradoResponse(
                    usuarioEncontrado.getId(),
                    usuarioEncontrado.getName(),
                    usuarioEncontrado.getSurname(),
                    usuarioEncontrado.getEmail(),
                    usuarioEncontrado.getNroDocument(),
                    usuarioEncontrado.getPhoneNumber(),
                    mejorScore,
                    usuarioEncontrado.getRoleName(),
                    usuarioEncontrado.getRoleId()
                );
                return Optional.of(response);
            }
            
            return Optional.empty();
            
        } catch (Exception e) {
            throw new RuntimeException("Error al procesar la huella dactilar optimizada: " + e.getMessage(), e);
        }
    }
    
    /**
     * Busca un usuario por su huella dactilar comparándola con todas las huellas en la base de datos
     * VERSIÓN TRADICIONAL (más lenta)
     * @param fingerprintBase64 Huella dactilar en formato Base64
     * @return Usuario encontrado con el score de coincidencia, o null si no hay coincidencia
     */
    public Optional<UsuarioEncontradoResponse> buscarUsuarioPorHuella(String fingerprintBase64) {
        try {
            // Crear template de la huella de búsqueda
            FingerprintTemplate templateBusqueda = crearTemplateDesdeBase64(fingerprintBase64);
            FingerprintMatcher matcher = new FingerprintMatcher(templateBusqueda);
            
            // Obtener todos los usuarios con huella dactilar
            List<User> usuariosConHuella = userRepository.findUsersWithFingerprint();
            
            double mejorScore = 0.0;
            User usuarioEncontrado = null;
            
            // Comparar con cada huella en la base de datos
            for (User usuario : usuariosConHuella) {
                try {
                    FingerprintTemplate templateUsuario = crearTemplateDesdeBase64(usuario.getFingerprint());
                    double score = matcher.match(templateUsuario);
                    
                    // Si el score es mayor al umbral y es el mejor hasta ahora
                    if (score >= UMBRAL_COINCIDENCIA && score > mejorScore) {
                        mejorScore = score;
                        usuarioEncontrado = usuario;
                    }
                } catch (Exception e) {
                    // Log del error pero continúa con el siguiente usuario
                    System.err.println("Error al procesar huella del usuario ID " + usuario.getId() + ": " + e.getMessage());
                }
            }
            
            // Si se encontró una coincidencia
            if (usuarioEncontrado != null) {
                // Obtener información del rol del usuario
                Optional<Object[]> userWithRole = userRepository.findUserWithRoleById(usuarioEncontrado.getId());
                
                UsuarioEncontradoResponse response;
                if (userWithRole.isPresent()) {
                    Object[] row = userWithRole.get();
                    String roleName = null;
                    Long roleId = null;
                    // Refuerzo: log de depuración
                    System.out.println("[DEBUG] Row length: " + row.length);
                    for (int i = 0; i < row.length; i++) {
                        System.out.println("[DEBUG] row[" + i + "]: " + row[i]);
                    }
                    if (row.length > 7 && row[7] != null) {
                        roleName = String.valueOf(row[7]);
                    }
                    if (row.length > 8 && row[8] != null) {
                        try {
                            roleId = Long.valueOf(row[8].toString());
                        } catch (Exception e) {
                            System.err.println("[ERROR] No se pudo convertir roleId: " + row[8]);
                        }
                    }
                    response = new UsuarioEncontradoResponse(
                        usuarioEncontrado.getId(),
                        usuarioEncontrado.getName(),
                        usuarioEncontrado.getSurname(),
                        usuarioEncontrado.getEmail(),
                        usuarioEncontrado.getNroDocument(),
                        usuarioEncontrado.getPhoneNumber(),
                        mejorScore,
                        roleName,
                        roleId
                    );
                } else {
                    // Si no se encuentra el rol, usar constructor sin rol
                    response = new UsuarioEncontradoResponse(
                        usuarioEncontrado.getId(),
                        usuarioEncontrado.getName(),
                        usuarioEncontrado.getSurname(),
                        usuarioEncontrado.getEmail(),
                        usuarioEncontrado.getNroDocument(),
                        usuarioEncontrado.getPhoneNumber(),
                        mejorScore
                    );
                }
                return Optional.of(response);
            }
            
            return Optional.empty();
            
        } catch (Exception e) {
            throw new RuntimeException("Error al procesar la huella dactilar: " + e.getMessage(), e);
        }
    }
    
    /**
     * Crea un FingerprintTemplate desde una cadena Base64
     * @param base64 Imagen de huella en formato Base64 (con o sin prefijo data URL)
     * @return FingerprintTemplate para comparación
     */
    private FingerprintTemplate crearTemplateDesdeBase64(String base64) throws IOException {
        // Limpiar el Base64 si tiene prefijo data URL
        String base64Limpio = limpiarBase64(base64);
        
        byte[] imageBytes = Base64.getDecoder().decode(base64Limpio);
        
        // Configura las opciones con DPI = 500 (recomendado)
        FingerprintImageOptions options = new FingerprintImageOptions().dpi(500);
        
        // Carga la imagen directamente desde los bytes PNG + opciones
        FingerprintImage image = new FingerprintImage(imageBytes, options);
        
        return new FingerprintTemplate(image);
    }
    
    /**
     * Limpia el Base64 removiendo prefijos data URL si existen
     * @param base64 Cadena Base64 que puede tener prefijo
     * @return Base64 limpio sin prefijos
     */
    private String limpiarBase64(String base64) {
        if (base64 == null || base64.trim().isEmpty()) {
            throw new IllegalArgumentException("Base64 no puede ser nulo o vacío");
        }
        
        // Remover espacios en blanco
        String limpio = base64.trim();
        
        // Si tiene prefijo data URL, extraer solo la parte Base64
        if (limpio.startsWith("data:")) {
            int commaIndex = limpio.indexOf(',');
            if (commaIndex != -1 && commaIndex < limpio.length() - 1) {
                limpio = limpio.substring(commaIndex + 1);
            }
        }
        
        return limpio;
    }
    
    /**
     * VERSIÓN OPTIMIZADA: Busca un usuario por DNI usando el caché
     * @param dni Número de documento del usuario
     * @param cacheService Servicio de caché con usuarios pre-cargados
     * @return Usuario encontrado con la misma estructura que búsqueda por huella
     */
    public Optional<UsuarioEncontradoResponse> buscarUsuarioPorDniOptimizado(String dni, FingerprintCacheService cacheService) {
        try {
            // Buscar en el caché de usuarios
            UserWithRole usuarioEncontrado = cacheService.getUserByDni(dni);
            
            if (usuarioEncontrado != null) {
                // Crear respuesta con score 100.0 para búsqueda exacta por DNI
                UsuarioEncontradoResponse response = new UsuarioEncontradoResponse(
                    usuarioEncontrado.getId(),
                    usuarioEncontrado.getName(),
                    usuarioEncontrado.getSurname(),
                    usuarioEncontrado.getEmail(),
                    usuarioEncontrado.getNroDocument(),
                    usuarioEncontrado.getPhoneNumber(),
                    100.0, // Score máximo para búsqueda exacta
                    usuarioEncontrado.getRoleName(),
                    usuarioEncontrado.getRoleId()
                );
                return Optional.of(response);
            }
            
            return Optional.empty();
            
        } catch (Exception e) {
            throw new RuntimeException("Error al buscar usuario por DNI optimizado: " + e.getMessage(), e);
        }
    }
    
    /**
     * VERSIÓN TRADICIONAL: Busca un usuario por DNI directamente en la base de datos
     * @param dni Número de documento del usuario
     * @return Usuario encontrado con la misma estructura que búsqueda por huella
     */
    public Optional<UsuarioEncontradoResponse> buscarUsuarioPorDni(String dni) {
        try {
            // Buscar usuario por DNI
            User usuario = userRepository.findByNroDocument(dni);
            
            if (usuario != null && usuario.getDeletedAt() == null) {
                // Obtener información del rol del usuario
                Optional<Object[]> userWithRole = userRepository.findUserWithRoleById(usuario.getId());
                
                UsuarioEncontradoResponse response;
                if (userWithRole.isPresent()) {
                    Object[] row = userWithRole.get();
                    String roleName = (String) row[7]; // role_name está en la posición 7
                    Long roleId = row[8] != null ? ((Number) row[8]).longValue() : null; // role_id está en la posición 8
                    
                    response = new UsuarioEncontradoResponse(
                        usuario.getId(),
                        usuario.getName(),
                        usuario.getSurname(),
                        usuario.getEmail(),
                        usuario.getNroDocument(),
                        usuario.getPhoneNumber(),
                        100.0, // Score máximo para búsqueda exacta
                        roleName,
                        roleId
                    );
                } else {
                    // Si no se encuentra el rol, usar constructor sin rol
                    response = new UsuarioEncontradoResponse(
                        usuario.getId(),
                        usuario.getName(),
                        usuario.getSurname(),
                        usuario.getEmail(),
                        usuario.getNroDocument(),
                        usuario.getPhoneNumber(),
                        100.0 // Score máximo para búsqueda exacta
                    );
                }
                return Optional.of(response);
            }
            
            return Optional.empty();
            
        } catch (Exception e) {
            throw new RuntimeException("Error al buscar usuario por DNI: " + e.getMessage(), e);
        }
    }
    
    /**
     * Obtiene todos los usuarios que tienen huella dactilar registrada
     * @return Lista de usuarios con huella dactilar
     */
    public List<User> obtenerUsuariosConHuella() {
        return userRepository.findUsersWithFingerprint();
    }
    
    /**
     * Obtiene el umbral de coincidencia utilizado
     * @return Umbral de coincidencia
     */
    public double getUmbralCoincidencia() {
        return UMBRAL_COINCIDENCIA;
    }
    
    /**
     * Valida un usuario por PIN ÚNICAMENTE (sin requerir DNI)
     * @param pin PIN de 4 dígitos
     * @return Usuario si el PIN es válido, null en caso contrario
     */
    public Optional<UsuarioEncontradoResponse> validarUsuarioPorSoloPin(String pin) {
        try {
            // Validar parámetros
            if (pin == null || pin.trim().isEmpty()) {
                throw new IllegalArgumentException("El PIN es requerido");
            }

            // Validar formato del PIN (4 dígitos)
            if (!pin.matches("\\d{4}")) {
                throw new IllegalArgumentException("El PIN debe tener exactamente 4 dígitos");
            }

            // Buscar usuario solo por PIN
            User usuario = userRepository.findByValidationPin(pin.trim());

            if (usuario != null && usuario.getDeletedAt() == null) {
                // Obtener información del rol del usuario
                Optional<Object[]> userWithRole = userRepository.findUserWithRoleById(usuario.getId());
                String roleName = null;
                Long roleId = null;
                if (userWithRole.isPresent()) {
                    Object result = userWithRole.get();
                    Object[] row;
                    if (result instanceof Object[] && ((Object[]) result).length == 1 && ((Object[]) result)[0] instanceof Object[]) {
                        // Es un array anidado, tomar el primero
                        row = (Object[]) ((Object[]) result)[0];
                    } else if (result instanceof Object[]) {
                        row = (Object[]) result;
                    } else {
                        row = new Object[0];
                    }
                    if (row.length > 7 && row[7] != null) {
                        roleName = String.valueOf(row[7]);
                    }
                    if (row.length > 8 && row[8] != null) {
                        try {
                            roleId = Long.valueOf(row[8].toString());
                        } catch (Exception e) {
                            System.err.println("[ERROR] No se pudo convertir roleId (PIN): " + row[8]);
                        }
                    }
                }
                UsuarioEncontradoResponse response = new UsuarioEncontradoResponse(
                    usuario.getId(),
                    usuario.getName(),
                    usuario.getSurname(),
                    usuario.getEmail(),
                    usuario.getNroDocument(),
                    usuario.getPhoneNumber(),
                    100.0,
                    roleName,
                    roleId
                );
                return Optional.of(response);
            }

            return Optional.empty();

        } catch (Exception e) {
            throw new RuntimeException("Error al validar PIN: " + e.getMessage(), e);
        }
    }
    
    /**
     * Valida un usuario por DNI y PIN de 4 dígitos
     * @param nroDocument Número de documento del usuario
     * @param pin PIN de 4 dígitos
     * @return Usuario si las credenciales son válidas, null en caso contrario
     */
    public Optional<UsuarioEncontradoResponse> validarUsuarioPorPin(String nroDocument, String pin) {
        try {
            // Validar parámetros
            if (nroDocument == null || nroDocument.trim().isEmpty()) {
                throw new IllegalArgumentException("El número de documento es requerido");
            }
            
            if (pin == null || pin.trim().isEmpty()) {
                throw new IllegalArgumentException("El PIN es requerido");
            }
            
            // Validar formato del PIN (4 dígitos)
            if (!pin.matches("\\d{4}")) {
                throw new IllegalArgumentException("El PIN debe tener exactamente 4 dígitos");
            }
            
            // Buscar usuario por DNI y PIN
            User usuario = userRepository.findByNroDocumentAndValidationPin(nroDocument.trim(), pin.trim());
            
            if (usuario != null && usuario.getDeletedAt() == null) {
                // Crear respuesta con datos del usuario
                UsuarioEncontradoResponse response = new UsuarioEncontradoResponse(
                    usuario.getId(),
                    usuario.getName(),
                    usuario.getSurname(),
                    usuario.getEmail(),
                    usuario.getNroDocument(),
                    usuario.getPhoneNumber(),
                    100.0 // Score de 100% para validación exitosa por PIN
                );
                return Optional.of(response);
            }
            
            return Optional.empty();
            
        } catch (Exception e) {
            throw new RuntimeException("Error al validar PIN: " + e.getMessage(), e);
        }
    }
    
    /**
     * Genera un nuevo PIN para un usuario específico
     * @param nroDocument Número de documento del usuario
     * @return El nuevo PIN generado
     */
    public String generarNuevoPinParaUsuario(String nroDocument) {
        try {
            User usuario = userRepository.findByNroDocument(nroDocument);
            if (usuario != null && usuario.getDeletedAt() == null) {
                String nuevoPin = usuario.regenerateValidationPin();
                userRepository.save(usuario);
                return nuevoPin;
            }
            throw new RuntimeException("Usuario no encontrado");
        } catch (Exception e) {
            throw new RuntimeException("Error al generar nuevo PIN: " + e.getMessage(), e);
        }
    }
    
    /**
     * Genera PINs para TODOS los usuarios activos del sistema
     * @return Mapa con DNI del usuario y su PIN generado
     */
    public java.util.Map<String, Object> generarPinesParaTodosLosUsuarios() {
        try {
            java.util.Map<String, Object> resultados = new java.util.HashMap<>();
            java.util.List<java.util.Map<String, String>> pinesAsignados = new java.util.ArrayList<>();
            
            // Obtener todos los usuarios que no tienen PIN
            List<User> usuariosSinPin = userRepository.findAll().stream()
                .filter(user -> user.getDeletedAt() == null && 
                               user.getNroDocument() != null && 
                               !user.getNroDocument().trim().isEmpty() &&
                               (user.getValidationPin() == null || user.getValidationPin().trim().isEmpty()))
                .collect(java.util.stream.Collectors.toList());
            
            int usuariosActualizados = 0;
            int intentosMax = 10; // Máximo 10 intentos por usuario
            
            for (User usuario : usuariosSinPin) {
                String nuevoPin = null;
                boolean pinUnico = false;
                int intentos = 0;
                
                // Intentar generar un PIN único
                while (!pinUnico && intentos < intentosMax) {
                    nuevoPin = generarPinAleatorio();
                    
                    // Verificar si el PIN ya existe
                    boolean existe = userRepository.findByValidationPin(nuevoPin) != null;
                    
                    if (!existe) {
                        pinUnico = true;
                    }
                    intentos++;
                }
                
                if (pinUnico && nuevoPin != null) {
                    usuario.setValidationPin(nuevoPin);
                    usuario.setUpdatedAt(java.time.LocalDateTime.now());
                    userRepository.save(usuario);
                    
                    // Crear un registro claro con información del usuario
                    java.util.Map<String, String> registro = new java.util.HashMap<>();
                    registro.put("dni", usuario.getNroDocument());
                    registro.put("pin", nuevoPin);
                    registro.put("nombre", usuario.getName() + " " + usuario.getSurname());
                    pinesAsignados.add(registro);
                    
                    usuariosActualizados++;
                } else {
                    System.err.println("No se pudo generar PIN único para usuario: " + usuario.getNroDocument());
                }
            }
            
            // Estructura clara de respuesta
            resultados.put("mensaje", "PINs generados exitosamente");
            resultados.put("usuariosActualizados", usuariosActualizados);
            resultados.put("usuariosOmitidos", usuariosSinPin.size() - usuariosActualizados);
            resultados.put("totalUsuariosSinPin", usuariosSinPin.size());
            resultados.put("pinesAsignados", pinesAsignados);
            
            return resultados;
            
        } catch (Exception e) {
            throw new RuntimeException("Error al generar PINs para todos los usuarios: " + e.getMessage(), e);
        }
    }
    
    /**
     * Genera un PIN aleatorio de 4 dígitos
     * @return PIN aleatorio como String
     */
    private String generarPinAleatorio() {
        java.util.Random random = new java.util.Random();
        int pin = 1000 + random.nextInt(9000); // Genera número entre 1000 y 9999
        return String.valueOf(pin);
    }
    
    /**
     * Borra todos los PINs de todos los usuarios del sistema
     * @return Mapa con estadísticas de la operación
     */
    public java.util.Map<String, String> borrarTodosLosPines() {
        try {
            java.util.Map<String, String> resultados = new java.util.HashMap<>();
            
            // Obtener todos los usuarios que tienen PIN
            List<User> usuariosConPin = userRepository.findAll().stream()
                .filter(user -> user.getValidationPin() != null && 
                               !user.getValidationPin().trim().isEmpty())
                .collect(java.util.stream.Collectors.toList());
            
            int usuariosProcesados = 0;
            
            for (User usuario : usuariosConPin) {
                usuario.setValidationPin(null);
                usuario.setUpdatedAt(java.time.LocalDateTime.now());
                userRepository.save(usuario);
                usuariosProcesados++;
            }
            
            // Agregar estadísticas al resultado
            resultados.put("_ESTADISTICAS_USUARIOS_PROCESADOS", String.valueOf(usuariosProcesados));
            resultados.put("_ESTADISTICAS_MENSAJE", "Todos los PINs han sido eliminados exitosamente");
            
            return resultados;
            
        } catch (Exception e) {
            throw new RuntimeException("Error al borrar todos los PINs: " + e.getMessage(), e);
        }
    }

    /**
     * Actualiza la huella dactilar de un usuario específico
     * @param userId ID del usuario
     * @param newFingerprintBase64 Nueva huella dactilar en formato Base64
     * @return true si se actualizó correctamente, false si no se encontró el usuario
     */
    public boolean actualizarHuellaUsuario(Long userId, String newFingerprintBase64) {
        try {
            Optional<User> userOptional = userRepository.findById(userId);
            
            if (userOptional.isPresent()) {
                User usuario = userOptional.get();
                
                // Validar que la nueva huella no esté vacía
                if (newFingerprintBase64 == null || newFingerprintBase64.trim().isEmpty()) {
                    throw new IllegalArgumentException("La nueva huella dactilar no puede estar vacía");
                }
                
                // Actualizar la huella dactilar
                usuario.setFingerprint(newFingerprintBase64.trim());
                usuario.setUpdatedAt(java.time.LocalDateTime.now());
                
                // Guardar en la base de datos
                userRepository.save(usuario);
                
                System.out.println("Huella actualizada exitosamente para usuario ID: " + userId);
                return true;
            } else {
                System.out.println("Usuario no encontrado con ID: " + userId);
                return false;
            }
            
        } catch (Exception e) {
            System.err.println("Error al actualizar huella para usuario ID " + userId + ": " + e.getMessage());
            throw new RuntimeException("Error al actualizar la huella dactilar: " + e.getMessage(), e);
        }
    }
}
