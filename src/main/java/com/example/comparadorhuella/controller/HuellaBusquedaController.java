package com.example.comparadorhuella.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.comparadorhuella.dto.HuellaBusquedaRequest;
import com.example.comparadorhuella.service.HuellaService;

@RestController
@RequestMapping("/api/huella")
public class HuellaBusquedaController {

    private final HuellaService huellaService;

    public HuellaBusquedaController(HuellaService huellaService) {
        this.huellaService = huellaService;
    }

    @PostMapping("/buscar")
    public ResponseEntity<?> buscarUsuarioPorHuella(@RequestBody HuellaBusquedaRequest request) {
        if (request == null || request.getFingerprint() == null || request.getFingerprint().isBlank()) {
            return ResponseEntity.badRequest().body(new ErrorResponse("La huella dactilar es requerida"));
        }

        try {
            return huellaService.buscarUsuarioPorHuella(request.getFingerprint())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse("No se encontró ningún usuario con esa huella dactilar")));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(new ErrorResponse("La huella dactilar no es válida"));
        } catch (RuntimeException exception) {
            return ResponseEntity.internalServerError()
                .body(new ErrorResponse("No se pudo completar la búsqueda"));
        }
    }

    public record ErrorResponse(String error) {}
}
