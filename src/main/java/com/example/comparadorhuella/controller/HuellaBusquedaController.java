package com.example.comparadorhuella.controller;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.comparadorhuella.cache.FingerprintCacheService;
import com.example.comparadorhuella.dto.ActualizarHuellaRequest;
import com.example.comparadorhuella.dto.DniBusquedaRequest;
import com.example.comparadorhuella.dto.GenerarPinRequest;
import com.example.comparadorhuella.dto.HuellaBusquedaRequest;
import com.example.comparadorhuella.dto.UserWithRole;
import com.example.comparadorhuella.dto.UsuarioEncontradoResponse;
import com.example.comparadorhuella.dto.ValidacionPinRequest;
import com.example.comparadorhuella.dto.ValidacionSoloPinRequest;
import com.example.comparadorhuella.service.HuellaService;

@RestController
@RequestMapping("/api/huella")
public class HuellaBusquedaController {
    
    @Autowired
    private HuellaService huellaService;
    
    @Autowired
    private FingerprintCacheService cacheService;
    
    /**
     * Endpoint para buscar un usuario por su huella dactilar
     * OPTIMIZADO: Usa el caché de templates pre-procesados para mayor velocidad
     * @param request Contiene la huella dactilar en formato Base64
     * @return Usuario encontrado con score de coincidencia, o 404 si no se encuentra
     */
    @PostMapping("/buscar")
    public ResponseEntity<?> buscarUsuarioPorHuella(@RequestBody HuellaBusquedaRequest request) {
        try {
            // Validar que se envió la huella
            if (request.getFingerprint() == null || request.getFingerprint().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("La huella dactilar es requerida"));
            }
            
            // Verificar si el caché está cargado para decidir qué método usar
            Optional<UsuarioEncontradoResponse> usuarioEncontrado;
            
            if (cacheService.isCacheLoaded()) {
                // Usar búsqueda optimizada con caché (MUCHO más rápido)
                usuarioEncontrado = huellaService.buscarUsuarioPorHuellaOptimizado(request.getFingerprint(), cacheService);
            } else {
                // Usar búsqueda tradicional (más lento pero funcional)
                usuarioEncontrado = huellaService.buscarUsuarioPorHuella(request.getFingerprint());
            }
            
            if (usuarioEncontrado.isPresent()) {
                return ResponseEntity.ok(usuarioEncontrado.get());
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse("No se encontró ningún usuario con esa huella dactilar"));
            }
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para buscar un usuario por su DNI
     * OPTIMIZADO: Usa el caché de usuarios pre-cargados para mayor velocidad
     * @param request Contiene el DNI del usuario
     * @return Usuario encontrado con la misma estructura que búsqueda por huella (score 100.0)
     */
    @PostMapping("/buscar-dni")
    public ResponseEntity<?> buscarUsuarioPorDni(@RequestBody DniBusquedaRequest request) {
        try {
            // Validar que se envió el DNI
            if (request.getDni() == null || request.getDni().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El DNI es requerido"));
            }
            
            // Verificar si el caché está cargado para decidir qué método usar
            Optional<UsuarioEncontradoResponse> usuarioEncontrado;
            
            if (cacheService.isCacheLoaded()) {
                // Usar búsqueda optimizada con caché (MUCHO más rápido)
                usuarioEncontrado = huellaService.buscarUsuarioPorDniOptimizado(request.getDni(), cacheService);
            } else {
                // Usar búsqueda tradicional (más lento pero funcional)
                usuarioEncontrado = huellaService.buscarUsuarioPorDni(request.getDni());
            }
            
            if (usuarioEncontrado.isPresent()) {
                return ResponseEntity.ok(usuarioEncontrado.get());
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse("No se encontró ningún usuario con ese DNI"));
            }
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para validar un usuario por DNI y PIN de 4 dígitos
     * @param request Contiene el DNI y PIN del usuario
     * @return Usuario encontrado si las credenciales son válidas, o 404/400 si no
     */
    @PostMapping("/validar-pin")
    public ResponseEntity<?> validarUsuarioPorPin(@RequestBody ValidacionPinRequest request) {
        try {
            // Validar que se enviaron los datos requeridos
            if (request.getNroDocument() == null || request.getNroDocument().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El número de documento es requerido"));
            }
            
            if (request.getPin() == null || request.getPin().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El PIN es requerido"));
            }
            
            // Validar formato del PIN
            if (!request.getPin().matches("\\d{4}")) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El PIN debe tener exactamente 4 dígitos"));
            }
            
            // Validar usuario
            Optional<UsuarioEncontradoResponse> usuarioEncontrado = 
                huellaService.validarUsuarioPorPin(request.getNroDocument(), request.getPin());
            
            if (usuarioEncontrado.isPresent()) {
                return ResponseEntity.ok(usuarioEncontrado.get());
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse("DNI o PIN incorrectos"));
            }
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para validar un usuario ÚNICAMENTE por PIN de 4 dígitos
     * @param request Contiene solo el PIN del usuario
     * @return Usuario encontrado si el PIN es válido, o 404/400 si no
     */
    @PostMapping("/validar-solo-pin")
    public ResponseEntity<?> validarUsuarioPorSoloPin(@RequestBody ValidacionSoloPinRequest request) {
        try {
            // Validar que se envió el PIN
            if (request.getPin() == null || request.getPin().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El PIN es requerido"));
            }
            
            // Validar formato del PIN
            if (!request.getPin().matches("\\d{4}")) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El PIN debe tener exactamente 4 dígitos"));
            }
            
            // Validar usuario
            Optional<UsuarioEncontradoResponse> usuarioEncontrado = 
                huellaService.validarUsuarioPorSoloPin(request.getPin());
            
            if (usuarioEncontrado.isPresent()) {
                return ResponseEntity.ok(usuarioEncontrado.get());
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse("PIN incorrecto"));
            }
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para generar un nuevo PIN para un usuario
     * @param request Contiene el DNI del usuario
     * @return El nuevo PIN generado
     */
    @PostMapping("/generar-pin")
    public ResponseEntity<?> generarNuevoPin(@RequestBody GenerarPinRequest request) {
        try {
            // Validar que se envió el DNI
            if (request.getNroDocument() == null || request.getNroDocument().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El número de documento es requerido"));
            }
            
            String nuevoPin = huellaService.generarNuevoPinParaUsuario(request.getNroDocument());
            
            return ResponseEntity.ok(new PinGeneradoResponse(
                "PIN generado exitosamente", 
                nuevoPin, 
                "Guarde este PIN en lugar seguro"
            ));
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para generar PINs para TODOS los usuarios del sistema
     * @return Mapa con DNI y PIN de todos los usuarios procesados
     */
    @PostMapping("/generar-pines-todos")
    public ResponseEntity<?> generarPinesParaTodos() {
        try {
            java.util.Map<String, Object> resultados = huellaService.generarPinesParaTodosLosUsuarios();
            
            return ResponseEntity.ok(resultados);
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para borrar TODOS los PINs del sistema
     * POST /api/huella/borrar-todos-los-pines
     * @return Estadísticas de la operación de borrado
     */
    @PostMapping("/borrar-todos-los-pines")
    public ResponseEntity<?> borrarTodosLosPines() {
        try {
            java.util.Map<String, String> resultados = huellaService.borrarTodosLosPines();
            
            String usuariosProcesados = resultados.get("_ESTADISTICAS_USUARIOS_PROCESADOS");
            String mensaje = resultados.get("_ESTADISTICAS_MENSAJE");
            
            return ResponseEntity.ok(new BorradoMasivoResponse(
                mensaje,
                "Se borraron los PINs de " + usuariosProcesados + " usuarios",
                "ATENCIÓN: Esta operación no se puede deshacer"
            ));
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para cargar todas las huellas de la DB en caché
     * ⚡ CRÍTICO: Ejecutar este endpoint al inicio para optimizar búsquedas
     * @return Información sobre el proceso de carga
     */
    @GetMapping("/load-cache")
    public ResponseEntity<?> cargarCache() {
        try {
            long startTime = System.currentTimeMillis();
            
            int templatesProceados = cacheService.loadCache();
            
            long endTime = System.currentTimeMillis();
            long tiempoTranscurrido = endTime - startTime;
            
            CacheLoadResponse response = new CacheLoadResponse(
                true,
                "Caché cargado exitosamente",
                templatesProceados,
                tiempoTranscurrido
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            CacheLoadResponse response = new CacheLoadResponse(
                false,
                "Error al cargar caché: " + e.getMessage(),
                0,
                0
            );
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(response);
        }
    }
    
    /**
     * Endpoint para obtener estadísticas del caché
     * @return Información sobre el estado actual del caché
     */
    @GetMapping("/cache-stats")
    public ResponseEntity<CacheStatsResponse> obtenerEstadisticasCache() {
        try {
            FingerprintCacheService.CacheStats stats = cacheService.getCacheStats();
            
            CacheStatsResponse response = new CacheStatsResponse(
                stats.isLoaded(),
                stats.getTemplatesCount(),
                stats.getUsersCount(),
                stats.isLoaded() ? "Caché activo y listo" : "Caché no cargado"
            );
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(null);
        }
    }

    /**
     * Endpoint para obtener todos los datos del caché
     * @return Lista de todos los usuarios con rol almacenados en caché
     */
    @PostMapping("/cache-data")
    public ResponseEntity<?> obtenerDatosCache(@RequestBody(required = false) java.util.Map<String, Object> request) {
        try {
            // Verificar password si se proporciona
            if (request != null && request.containsKey("password")) {
                String password = (String) request.get("password");
                String expectedPassword = System.getenv("CACHE_DATA_PASSWORD");
                if (expectedPassword == null || !expectedPassword.equals(password)) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Password incorrecto"));
                }
            }
            
            if (!cacheService.isCacheLoaded()) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new ErrorResponse("El caché no está cargado. Use /load-cache primero."));
            }
            
            java.util.Collection<UserWithRole> cacheData = cacheService.getAllCacheData();
            
            // Crear respuesta en el formato que espera el frontend
            CacheDataResponse response = new CacheDataResponse(
                true,
                "Datos obtenidos exitosamente",
                cacheData.size(),
                cacheData
            );
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new CacheDataResponse(
                    false,
                    "Error al obtener datos del caché: " + e.getMessage(),
                    0,
                    java.util.Collections.emptyList()
                ));
        }
    }
    
    /**
     * Endpoint para limpiar el caché
     * @return Confirmación de limpieza
     */
    @DeleteMapping("/clear-cache")
    public ResponseEntity<?> limpiarCache() {
        try {
            cacheService.clearCache();
            return ResponseEntity.ok(new SuccessResponse("Caché limpiado exitosamente"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error al limpiar caché: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para actualizar la huella dactilar de un usuario
     * @param request Contiene el ID del usuario y la nueva huella dactilar en Base64
     * @return Respuesta de éxito o error
     */
    @PutMapping("/actualizar-huella")
    public ResponseEntity<?> actualizarHuellaUsuario(@RequestBody ActualizarHuellaRequest request) {
        try {
            // Validar datos de entrada
            if (request.getUserId() == null) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("El ID del usuario es requerido"));
            }
            
            if (request.getNewFingerprint() == null || request.getNewFingerprint().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("La nueva huella dactilar es requerida"));
            }
            
            // Intentar actualizar la huella
            boolean actualizado = huellaService.actualizarHuellaUsuario(
                request.getUserId(), 
                request.getNewFingerprint()
            );
            
            if (actualizado) {
                // Limpiar caché para forzar recarga con la nueva huella
                cacheService.clearCache();
                System.out.println("Caché limpiado después de actualizar huella para usuario ID: " + request.getUserId());
                
                return ResponseEntity.ok(new ActualizarHuellaResponse(
                    true,
                    "Huella dactilar actualizada exitosamente",
                    request.getUserId()
                ));
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse("Usuario no encontrado"));
            }
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                .body(new ErrorResponse("Datos inválidos: " + e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Error interno del servidor: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint para obtener información sobre el servicio de huellas
     * @return Información del servicio
     */
    @GetMapping("/info")
    public ResponseEntity<HuellaServiceInfo> obtenerInfoServicio() {
        try {
            int totalUsuariosConHuella = huellaService.obtenerUsuariosConHuella().size();
            double umbralCoincidencia = huellaService.getUmbralCoincidencia();
            
            HuellaServiceInfo info = new HuellaServiceInfo(
                "Servicio de Búsqueda por Huella Dactilar",
                "Permite buscar usuarios registrados mediante su huella dactilar",
                totalUsuariosConHuella,
                umbralCoincidencia
            );
            
            return ResponseEntity.ok(info);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(null);
        }
    }
    
    // Clase interna para respuestas de error
    public static class ErrorResponse {
        private String error;
        private long timestamp;
        
        public ErrorResponse(String error) {
            this.error = error;
            this.timestamp = System.currentTimeMillis();
        }
        
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para respuestas exitosas
    public static class SuccessResponse {
        private String message;
        private long timestamp;
        
        public SuccessResponse(String message) {
            this.message = message;
            this.timestamp = System.currentTimeMillis();
        }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para respuestas de carga de caché
    public static class CacheLoadResponse {
        private boolean success;
        private String message;
        private int templatesLoaded;
        private long loadTimeMs;
        private long timestamp;
        
        public CacheLoadResponse(boolean success, String message, int templatesLoaded, long loadTimeMs) {
            this.success = success;
            this.message = message;
            this.templatesLoaded = templatesLoaded;
            this.loadTimeMs = loadTimeMs;
            this.timestamp = System.currentTimeMillis();
        }
        
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        
        public int getTemplatesLoaded() { return templatesLoaded; }
        public void setTemplatesLoaded(int templatesLoaded) { this.templatesLoaded = templatesLoaded; }
        
        public long getLoadTimeMs() { return loadTimeMs; }
        public void setLoadTimeMs(long loadTimeMs) { this.loadTimeMs = loadTimeMs; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para estadísticas del caché
    public static class CacheStatsResponse {
        private boolean cacheLoaded;
        private int templatesCount;
        private int usersCount;
        private String status;
        private long timestamp;
        
        public CacheStatsResponse(boolean cacheLoaded, int templatesCount, int usersCount, String status) {
            this.cacheLoaded = cacheLoaded;
            this.templatesCount = templatesCount;
            this.usersCount = usersCount;
            this.status = status;
            this.timestamp = System.currentTimeMillis();
        }
        
        public boolean isCacheLoaded() { return cacheLoaded; }
        public void setCacheLoaded(boolean cacheLoaded) { this.cacheLoaded = cacheLoaded; }
        
        public int getTemplatesCount() { return templatesCount; }
        public void setTemplatesCount(int templatesCount) { this.templatesCount = templatesCount; }
        
        public int getUsersCount() { return usersCount; }
        public void setUsersCount(int usersCount) { this.usersCount = usersCount; }
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para información del servicio
    public static class HuellaServiceInfo {
        private String nombre;
        private String descripcion;
        private int totalUsuariosConHuella;
        private double umbralCoincidencia;
        
        public HuellaServiceInfo(String nombre, String descripcion, 
                               int totalUsuariosConHuella, double umbralCoincidencia) {
            this.nombre = nombre;
            this.descripcion = descripcion;
            this.totalUsuariosConHuella = totalUsuariosConHuella;
            this.umbralCoincidencia = umbralCoincidencia;
        }
        
        public String getNombre() { return nombre; }
        public void setNombre(String nombre) { this.nombre = nombre; }
        
        public String getDescripcion() { return descripcion; }
        public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
        
        public int getTotalUsuariosConHuella() { return totalUsuariosConHuella; }
        public void setTotalUsuariosConHuella(int totalUsuariosConHuella) { 
            this.totalUsuariosConHuella = totalUsuariosConHuella; 
        }
        
        public double getUmbralCoincidencia() { return umbralCoincidencia; }
        public void setUmbralCoincidencia(double umbralCoincidencia) { 
            this.umbralCoincidencia = umbralCoincidencia; 
        }
    }
    
    // Clase interna para respuesta de PIN generado
    public static class PinGeneradoResponse {
        private String mensaje;
        private String pin;
        private String nota;
        private long timestamp;
        
        public PinGeneradoResponse(String mensaje, String pin, String nota) {
            this.mensaje = mensaje;
            this.pin = pin;
            this.nota = nota;
            this.timestamp = System.currentTimeMillis();
        }
        
        public String getMensaje() { return mensaje; }
        public void setMensaje(String mensaje) { this.mensaje = mensaje; }
        
        public String getPin() { return pin; }
        public void setPin(String pin) { this.pin = pin; }
        
        public String getNota() { return nota; }
        public void setNota(String nota) { this.nota = nota; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para respuesta de generación masiva de PINs
    public static class GeneracionMasivaResponse {
        private String mensaje;
        private java.util.Map<String, String> pinesGenerados;
        private String nota;
        private long timestamp;
        
        public GeneracionMasivaResponse(String mensaje, java.util.Map<String, String> pinesGenerados, String nota) {
            this.mensaje = mensaje;
            this.pinesGenerados = pinesGenerados;
            this.nota = nota;
            this.timestamp = System.currentTimeMillis();
        }
        
        public String getMensaje() { return mensaje; }
        public void setMensaje(String mensaje) { this.mensaje = mensaje; }
        
        public java.util.Map<String, String> getPinesGenerados() { return pinesGenerados; }
        public void setPinesGenerados(java.util.Map<String, String> pinesGenerados) { this.pinesGenerados = pinesGenerados; }
        
        public String getNota() { return nota; }
        public void setNota(String nota) { this.nota = nota; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para respuesta de borrado masivo de PINs
    public static class BorradoMasivoResponse {
        private String mensaje;
        private String detalle;
        private String nota;
        private long timestamp;
        
        public BorradoMasivoResponse(String mensaje, String detalle, String nota) {
            this.mensaje = mensaje;
            this.detalle = detalle;
            this.nota = nota;
            this.timestamp = System.currentTimeMillis();
        }
        
        public String getMensaje() { return mensaje; }
        public void setMensaje(String mensaje) { this.mensaje = mensaje; }
        
        public String getDetalle() { return detalle; }
        public void setDetalle(String detalle) { this.detalle = detalle; }
        
        public String getNota() { return nota; }
        public void setNota(String nota) { this.nota = nota; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para respuesta de datos del caché
    public static class CacheDataResponse {
        private boolean success;
        private String message;
        private int totalRows;
        private java.util.Collection<?> data;
        private long timestamp;
        
        public CacheDataResponse(boolean success, String message, int totalRows, java.util.Collection<?> data) {
            this.success = success;
            this.message = message;
            this.totalRows = totalRows;
            this.data = data;
            this.timestamp = System.currentTimeMillis();
        }
        
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        
        public int getTotalRows() { return totalRows; }
        public void setTotalRows(int totalRows) { this.totalRows = totalRows; }
        
        public java.util.Collection<?> getData() { return data; }
        public void setData(java.util.Collection<?> data) { this.data = data; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Clase interna para respuestas de actualización de huella
    public static class ActualizarHuellaResponse {
        private boolean success;
        private String message;
        private Long userId;
        private long timestamp;
        
        public ActualizarHuellaResponse(boolean success, String message, Long userId) {
            this.success = success;
            this.message = message;
            this.userId = userId;
            this.timestamp = System.currentTimeMillis();
        }
        
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
}
