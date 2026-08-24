package com.example.comparadorhuella.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.example.comparadorhuella.dto.HuellaBusquedaRequest;
import com.example.comparadorhuella.dto.UsuarioEncontradoResponse;
import com.example.comparadorhuella.service.HuellaService;

@ExtendWith(MockitoExtension.class)
class HuellaBusquedaControllerTests {

    @Mock
    private HuellaService huellaService;

    private HuellaBusquedaController controller;

    @BeforeEach
    void setUp() {
        controller = new HuellaBusquedaController(huellaService);
    }

    @Test
    void devuelveBadRequestCuandoFaltaLaHuella() {
        ResponseEntity<?> response = controller.buscarUsuarioPorHuella(new HuellaBusquedaRequest(" "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void devuelveNotFoundCuandoNoExisteCoincidencia() {
        when(huellaService.buscarUsuarioPorHuella("base64")).thenReturn(Optional.empty());

        ResponseEntity<?> response = controller.buscarUsuarioPorHuella(new HuellaBusquedaRequest("base64"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void devuelveElUsuarioCuandoExisteCoincidencia() {
        UsuarioEncontradoResponse usuario = new UsuarioEncontradoResponse(
            1L, "Ana", "Pérez", "ana@example.com", "12345678", "999999999", 42.0);
        when(huellaService.buscarUsuarioPorHuella("base64")).thenReturn(Optional.of(usuario));

        ResponseEntity<?> response = controller.buscarUsuarioPorHuella(new HuellaBusquedaRequest("base64"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(usuario);
    }
}
