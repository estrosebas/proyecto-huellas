package com.example.comparadorhuella.cache;

import com.example.comparadorhuella.entity.User;
import com.example.comparadorhuella.dto.UserWithRole;
import com.example.comparadorhuella.repository.UserRepository;
import com.machinezoo.sourceafis.FingerprintTemplate;
import com.machinezoo.sourceafis.FingerprintImage;
import com.machinezoo.sourceafis.FingerprintImageOptions;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Servicio de caché para almacenar templates de huellas dactilares pre-procesados
 * Esto mejora significativamente el rendimiento al evitar procesar los Base64 
 * cada vez que se hace una búsqueda
 */
@Service
public class FingerprintCacheService {
    
    @Autowired
    private UserRepository userRepository;
    
    // Map thread-safe para almacenar templates pre-procesados
    // Key: ID del usuario, Value: Template de huella procesado
    private final Map<Long, FingerprintTemplate> fingerprintCache = new ConcurrentHashMap<>();
    
    // Map para mantener información del usuario con rol asociada al template
    // Key: ID del usuario, Value: Datos del usuario con rol
    private final Map<Long, UserWithRole> userWithRoleCache = new ConcurrentHashMap<>();
    
    // Flag para saber si el caché está cargado
    private volatile boolean cacheLoaded = false;
    
    /**
     * Inicializa automáticamente el caché cuando la aplicación está lista
     * Se ejecuta después de que Spring Boot haya terminado de inicializar completamente
     */
    @EventListener(ApplicationReadyEvent.class)
    public void initCacheOnStartup() {
        try {
            System.out.println("🚀 Iniciando carga automática del caché al arrancar la aplicación...");
            long startTime = System.currentTimeMillis();
            
            int templatesProceados = loadCache();
            
            long endTime = System.currentTimeMillis();
            long tiempoTranscurrido = endTime - startTime;
            
            System.out.println("✅ Caché inicializado automáticamente:");
            System.out.println("   - Templates cargados: " + templatesProceados);
            System.out.println("   - Tiempo transcurrido: " + tiempoTranscurrido + "ms");
            System.out.println("🎯 Sistema listo para recibir consultas de huellas dactilares");
            
        } catch (Exception e) {
            System.err.println("❌ Error al inicializar caché automáticamente: " + e.getMessage());
            System.err.println("⚠️  El caché deberá ser cargado manualmente usando /api/huella/load-cache");
        }
    }
    
    /**
     * Carga todas las huellas de la base de datos y las convierte a templates
     * Este método debe ser llamado una vez al inicio o cuando se actualice la información
     * @return Número de templates cargados exitosamente
     */
    public int loadCache() {
        try {
            // Limpiar caché existente
            fingerprintCache.clear();
            userWithRoleCache.clear();
            
            // Obtener todos los usuarios con huella dactilar y su rol
            List<Object[]> usuariosConHuellaYRol = userRepository.findUsersWithFingerprintAndRole();
            
            int templatesProceados = 0;
            int errores = 0;
            
            System.out.println("🚀 Iniciando carga de caché de huellas dactilares con roles...");
            System.out.println("📊 Total de usuarios con huella: " + usuariosConHuellaYRol.size());
            
            for (Object[] row : usuariosConHuellaYRol) {
                try {
                    // Extraer datos del resultado SQL
                    Long id = ((Number) row[0]).longValue();
                    String name = (String) row[1];
                    String surname = (String) row[2];
                    String email = (String) row[3];
                    String nroDocument = (String) row[4];
                    String phoneNumber = (String) row[5];
                    String fingerprint = (String) row[6];
                    String roleName = (String) row[7];
                    Long roleId = row[8] != null ? ((Number) row[8]).longValue() : null;
                    
                    // Crear objeto User temporal para el caché
                    User usuario = new User();
                    usuario.setId(id);
                    usuario.setName(name);
                    usuario.setSurname(surname);
                    usuario.setEmail(email);
                    usuario.setNroDocument(nroDocument);
                    usuario.setPhoneNumber(phoneNumber);
                    usuario.setFingerprint(fingerprint);
                    
                    // Crear UserWithRole
                    UserWithRole userWithRole = new UserWithRole(usuario, roleName, roleId);
                    
                    // Convertir Base64 a Template
                    FingerprintTemplate template = crearTemplateDesdeBase64(fingerprint);
                    
                    // Almacenar en caché
                    fingerprintCache.put(id, template);
                    userWithRoleCache.put(id, userWithRole);
                    
                    templatesProceados++;
                    
                    // Log de progreso cada 10 templates
                    if (templatesProceados % 10 == 0) {
                        System.out.println("✅ Procesados: " + templatesProceados + "/" + usuariosConHuellaYRol.size());
                    }
                    
                } catch (Exception e) {
                    errores++;
                    System.err.println("❌ Error procesando huella del usuario: " + e.getMessage());
                }
            }
            
            cacheLoaded = true;
            
            System.out.println("🎉 Caché cargado exitosamente!");
            System.out.println("✅ Templates procesados: " + templatesProceados);
            System.out.println("❌ Errores: " + errores);
            System.out.println("💾 Memoria utilizada: ~" + (templatesProceados * 2) + "KB");
            
            return templatesProceados;
            
        } catch (Exception e) {
            System.err.println("💥 Error crítico cargando caché: " + e.getMessage());
            cacheLoaded = false;
            throw new RuntimeException("Error al cargar caché de huellas: " + e.getMessage(), e);
        }
    }
    
    /**
     * Obtiene el template de huella desde el caché
     * @param userId ID del usuario
     * @return Template de huella o null si no existe
     */
    public FingerprintTemplate getTemplate(Long userId) {
        return fingerprintCache.get(userId);
    }
    
    /**
     * Obtiene la información del usuario con rol desde el caché
     * @param userId ID del usuario
     * @return Datos del usuario con rol o null si no existe
     */
    public UserWithRole getUserWithRole(Long userId) {
        return userWithRoleCache.get(userId);
    }
    
    /**
     * Busca un usuario por su DNI en el caché
     * @param dni Número de documento del usuario
     * @return Datos del usuario con rol o null si no existe
     */
    public UserWithRole getUserByDni(String dni) {
        if (dni == null || dni.trim().isEmpty()) {
            return null;
        }
        
        String dniLimpio = dni.trim();
        
        // Buscar en el caché de usuarios por DNI
        for (UserWithRole userWithRole : userWithRoleCache.values()) {
            if (dniLimpio.equals(userWithRole.getNroDocument())) {
                return userWithRole;
            }
        }
        
        return null;
    }
    
    /**
     * Obtiene la información del usuario desde el caché (sin rol)
     * @param userId ID del usuario
     * @return Datos del usuario o null si no existe
     */
    public User getUser(Long userId) {
        UserWithRole userWithRole = userWithRoleCache.get(userId);
        return userWithRole != null ? userWithRole.getUser() : null;
    }
    
    /**
     * Obtiene todos los templates almacenados en caché
     * @return Map con todos los templates (Key: userId, Value: template)
     */
    public Map<Long, FingerprintTemplate> getAllTemplates() {
        return Map.copyOf(fingerprintCache); // Copia inmutable para seguridad
    }
    
    /**
     * Obtiene todos los usuarios con rol almacenados en caché
     * @return Map con todos los usuarios con rol (Key: userId, Value: userWithRole)
     */
    public Map<Long, UserWithRole> getAllUsersWithRole() {
        return Map.copyOf(userWithRoleCache); // Copia inmutable para seguridad
    }
    
    /**
     * Obtiene todos los usuarios almacenados en caché (sin rol)
     * @return Map con todos los usuarios (Key: userId, Value: user)
     */
    public Map<Long, User> getAllUsers() {
        return userWithRoleCache.entrySet().stream()
            .collect(java.util.stream.Collectors.toMap(
                Map.Entry::getKey, 
                entry -> entry.getValue().getUser()
            ));
    }
    
    /**
     * Verifica si el caché está cargado y listo para usar
     * @return true si el caché está cargado, false en caso contrario
     */
    public boolean isCacheLoaded() {
        return cacheLoaded;
    }
    
    /**
     * Obtiene estadísticas del caché
     * @return Información sobre el estado del caché
     */
    public CacheStats getCacheStats() {
        return new CacheStats(
            fingerprintCache.size(),
            userWithRoleCache.size(),
            cacheLoaded
        );
    }
    
    /**
     * Limpia completamente el caché
     */
    public void clearCache() {
        fingerprintCache.clear();
        userWithRoleCache.clear();
        cacheLoaded = false;
        System.out.println("🧹 Caché limpiado completamente");
    }
    
    /**
     * Crea un FingerprintTemplate desde una cadena Base64
     * @param base64 Imagen de huella en formato Base64
     * @return FingerprintTemplate para comparación
     */
    private FingerprintTemplate crearTemplateDesdeBase64(String base64) throws IOException {
        if (base64 == null || base64.trim().isEmpty()) {
            throw new IllegalArgumentException("Base64 no puede ser nulo o vacío");
        }
        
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
     */
    private String limpiarBase64(String base64) {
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
     * Obtiene todos los datos del caché (usuarios con información completa)
     * Método protegido para debugging y administración
     * @return Lista de todos los usuarios con rol almacenados en caché
     */
    public java.util.Collection<UserWithRole> getAllCacheData() {
        return userWithRoleCache.values();
    }
    
    /**
     * Clase para estadísticas del caché
     */
    public static class CacheStats {
        private final int templatesCount;
        private final int usersCount;
        private final boolean loaded;
        
        public CacheStats(int templatesCount, int usersCount, boolean loaded) {
            this.templatesCount = templatesCount;
            this.usersCount = usersCount;
            this.loaded = loaded;
        }
        
        public int getTemplatesCount() { return templatesCount; }
        public int getUsersCount() { return usersCount; }
        public boolean isLoaded() { return loaded; }
    }
}