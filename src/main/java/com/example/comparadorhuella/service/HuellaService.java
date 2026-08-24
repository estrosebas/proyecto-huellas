package com.example.comparadorhuella.service;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.example.comparadorhuella.dto.UsuarioEncontradoResponse;
import com.example.comparadorhuella.entity.User;
import com.example.comparadorhuella.repository.UserRepository;
import com.machinezoo.sourceafis.FingerprintImage;
import com.machinezoo.sourceafis.FingerprintImageOptions;
import com.machinezoo.sourceafis.FingerprintMatcher;
import com.machinezoo.sourceafis.FingerprintTemplate;

@Service
public class HuellaService {

    private static final double UMBRAL_COINCIDENCIA = 30.0;

    private final UserRepository userRepository;

    public HuellaService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<UsuarioEncontradoResponse> buscarUsuarioPorHuella(String fingerprintBase64) {
        FingerprintTemplate templateBusqueda = crearTemplateSolicitud(fingerprintBase64);
        FingerprintMatcher matcher = new FingerprintMatcher(templateBusqueda);
        List<User> usuarios = userRepository.findUsersWithFingerprint();

        User mejorCoincidencia = null;
        double mejorScore = 0.0;

        for (User usuario : usuarios) {
            try {
                double score = matcher.match(crearTemplate(usuario.getFingerprint()));
                if (score >= UMBRAL_COINCIDENCIA && score > mejorScore) {
                    mejorCoincidencia = usuario;
                    mejorScore = score;
                }
            } catch (IOException | IllegalArgumentException exception) {
                // Una huella almacenada inválida no debe interrumpir toda la búsqueda.
            }
        }

        if (mejorCoincidencia == null) {
            return Optional.empty();
        }

        return Optional.of(crearRespuesta(mejorCoincidencia, mejorScore));
    }

    private FingerprintTemplate crearTemplateSolicitud(String base64) {
        try {
            return crearTemplate(base64);
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalArgumentException("La huella enviada no es válida", exception);
        }
    }

    private FingerprintTemplate crearTemplate(String base64) throws IOException {
        String contenido = limpiarBase64(base64);
        byte[] imagen = Base64.getDecoder().decode(contenido);
        FingerprintImageOptions options = new FingerprintImageOptions().dpi(500);
        return new FingerprintTemplate(new FingerprintImage(imagen, options));
    }

    private String limpiarBase64(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalArgumentException("Base64 vacío");
        }

        String contenido = base64.trim();
        if (contenido.startsWith("data:")) {
            int separador = contenido.indexOf(',');
            if (separador < 0 || separador == contenido.length() - 1) {
                throw new IllegalArgumentException("Data URL inválida");
            }
            contenido = contenido.substring(separador + 1);
        }
        return contenido;
    }

    private UsuarioEncontradoResponse crearRespuesta(User usuario, double score) {
        Optional<Object[]> resultadoRol = userRepository.findUserWithRoleById(usuario.getId());
        if (resultadoRol.isEmpty()) {
            return respuestaSinRol(usuario, score);
        }

        Object[] fila = resultadoRol.get();
        String roleName = fila.length > 7 && fila[7] != null ? fila[7].toString() : null;
        Long roleId = fila.length > 8 && fila[8] != null ? Long.valueOf(fila[8].toString()) : null;

        return new UsuarioEncontradoResponse(
            usuario.getId(), usuario.getName(), usuario.getSurname(), usuario.getEmail(),
            usuario.getNroDocument(), usuario.getPhoneNumber(), score, roleName, roleId);
    }

    private UsuarioEncontradoResponse respuestaSinRol(User usuario, double score) {
        return new UsuarioEncontradoResponse(
            usuario.getId(), usuario.getName(), usuario.getSurname(), usuario.getEmail(),
            usuario.getNroDocument(), usuario.getPhoneNumber(), score);
    }
}
