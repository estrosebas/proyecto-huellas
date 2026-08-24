package com.example.comparadorhuella;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;

import com.machinezoo.sourceafis.FingerprintTemplate;
import com.machinezoo.sourceafis.FingerprintMatcher;
import com.machinezoo.sourceafis.*;
import com.machinezoo.sourceafis.FingerprintImage;
import com.example.comparadorhuella.repository.UserRepository;
import com.example.comparadorhuella.entity.User;
import com.example.comparadorhuella.dto.UserMatchResponse;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
@RestController
@RequestMapping("/huella")
public class HuellaController {

    @Autowired
    private UserRepository userRepository;

    @PostMapping("/comparar")
    public ResponseEntity<Boolean> compararHuellas(@RequestBody HuellaRequest request) {
        try {
            FingerprintTemplate huella1 = crearTemplateDesdeBase64(request.getBase64_1());
            FingerprintTemplate huella2 = crearTemplateDesdeBase64(request.getBase64_2());

            double score = new FingerprintMatcher(huella1).match(huella2);

            boolean coincide = score >= 30; // Umbral sugerido por SourceAFIS
            return ResponseEntity.ok(coincide);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(false);
        }
    }

    @PostMapping("/buscar")
    public ResponseEntity<?> buscarHuellaEnBaseDatos(@RequestBody HuellaBusquedaRequest request) {
        try {
            // Crear template de la huella recibida
            FingerprintTemplate huellaRecibida = crearTemplateDesdeBase64(request.getHuella_base64());
            
            // Obtener todos los usuarios con huella dactilar registrada
            List<User> usuarios = userRepository.findUsersWithFingerprint();
            
            // Comparar la huella recibida con cada huella en la base de datos
            for (User usuario : usuarios) {
                try {
                    // Crear template de la huella almacenada en la base de datos
                    FingerprintTemplate huellaAlmacenada = crearTemplateDesdeBase64(usuario.getFingerprint());
                    
                    // Comparar las huellas
                    double score = new FingerprintMatcher(huellaRecibida).match(huellaAlmacenada);
                    
                    // Si encuentra un match (umbral >= 40)
                    if (score >= 40) {
                        UserMatchResponse response = new UserMatchResponse(usuario, score);
                        return ResponseEntity.ok(response);
                    }
                } catch (Exception e) {
                    // Si hay error con la huella de un usuario específico, continúa con el siguiente
                    System.err.println("Error procesando huella del usuario ID: " + usuario.getId() + " - " + e.getMessage());
                    continue;
                }
            }
            
            // Si no encuentra ningún match
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("{\"message\": \"No se encontró ninguna coincidencia de huella dactilar\"}");
            
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body("{\"error\": \"Error procesando la solicitud: " + e.getMessage() + "\"}");
        }
    }

    private FingerprintTemplate crearTemplateDesdeBase64(String base64) throws IOException {
        byte[] imageBytes = Base64.getDecoder().decode(base64);

        // Configura las opciones con DPI = 500 (recomendado)
        FingerprintImageOptions options = new FingerprintImageOptions().dpi(500);

        // Carga la imagen directamente desde los bytes PNG + opciones
        FingerprintImage image = new FingerprintImage(imageBytes, options);

        return new FingerprintTemplate(image);
    }
}