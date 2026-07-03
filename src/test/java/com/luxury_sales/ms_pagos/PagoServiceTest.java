package com.luxury_sales.ms_pagos;

import com.luxury_sales.ms_pagos.dto.PagoRequestDTO;
import com.luxury_sales.ms_pagos.dto.PagoResponseDTO;
import com.luxury_sales.ms_pagos.dto.ProductoResponseDTO;
import com.luxury_sales.ms_pagos.model.Pago;
import com.luxury_sales.ms_pagos.repository.PagoRepository;
import com.luxury_sales.ms_pagos.service.PagoService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PagoServiceTest {

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private WebClient.Builder webClientBuilder;

    @Mock
    private WebClient webClient;

    @Mock
    private WebClient.RequestHeadersUriSpec requestHeadersUriSpec;

    @Mock
    private WebClient.RequestHeadersSpec requestHeadersSpec;

    @Mock
    private WebClient.ResponseSpec responseSpec;

    @InjectMocks
    private PagoService pagoService;

    private Pago pago1;
    private Pago pago2;
    private PagoRequestDTO requestDTO;
    private ProductoResponseDTO productoResponse;

    @BeforeEach
    void setUp() {
        pago1 = new Pago();
        pago1.setId(1L);
        pago1.setProductoId(1L);
        pago1.setCantidad(2);
        pago1.setTotalPagado(91980.0);
        pago1.setMetodoPago("TARJETA");

        pago2 = new Pago();
        pago2.setId(2L);
        pago2.setProductoId(3L);
        pago2.setCantidad(1);
        pago2.setTotalPagado(12000.0);
        pago2.setMetodoPago("EFECTIVO");

        requestDTO = new PagoRequestDTO();
        requestDTO.setProductoId(1L);
        requestDTO.setCantidad(2);
        requestDTO.setMetodoPago("TARJETA");

        // Producto que devuelve ms-producto (Pastillas de Freno a 45990)
        productoResponse = new ProductoResponseDTO();
        productoResponse.setPrecio("45990");
    }

    // --- TEST 1: obtener todos los pagos ---
    @Test
    void obtenerTodos_debeRetornarListaDePagos() {
        // GIVEN
        when(pagoRepository.findAll()).thenReturn(Arrays.asList(pago1, pago2));

        // WHEN
        List<PagoResponseDTO> resultado = pagoService.obtenerTodos();

        // THEN
        assertNotNull(resultado);
        assertEquals(2, resultado.size());
        assertEquals("TARJETA", resultado.get(0).getMetodoPago());
        assertEquals("EFECTIVO", resultado.get(1).getMetodoPago());
        verify(pagoRepository, times(1)).findAll();
    }

    // --- TEST 2: obtener pago por ID que existe ---
    @Test
    void obtenerPorId_cuandoExiste_debeRetornarPago() {
        // GIVEN
        when(pagoRepository.findById(1L)).thenReturn(Optional.of(pago1));

        // WHEN
        Optional<PagoResponseDTO> resultado = pagoService.obtenerPorId(1L);

        // THEN
        assertTrue(resultado.isPresent());
        assertEquals(1L, resultado.get().getId());
        assertEquals(91980.0, resultado.get().getTotalPagado());
        assertEquals("TARJETA", resultado.get().getMetodoPago());
    }

    // --- TEST 3: obtener pago por ID que NO existe ---
    @Test
    void obtenerPorId_cuandoNoExiste_debeRetornarEmpty() {
        // GIVEN
        when(pagoRepository.findById(99L)).thenReturn(Optional.empty());

        // WHEN
        Optional<PagoResponseDTO> resultado = pagoService.obtenerPorId(99L);

        // THEN
        assertFalse(resultado.isPresent());
    }

    // --- TEST 4: procesar pago exitosamente con WebClient mockeado ---
    @Test
    @SuppressWarnings("unchecked")
    void procesarPago_productoExiste_debeCalcularTotalYGuardar() {
        // GIVEN — simulamos la cadena de WebClient
        when(webClientBuilder.build()).thenReturn(webClient);
        when(webClient.get()).thenReturn(requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri(anyString())).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.bodyToMono(ProductoResponseDTO.class))
            .thenReturn(Mono.just(productoResponse));
        when(pagoRepository.save(any(Pago.class))).thenReturn(pago1);

        // WHEN
        PagoResponseDTO resultado = pagoService.procesarPago(requestDTO);

        // THEN
        assertNotNull(resultado);
        // 2 unidades x 45990 = 91980
        assertEquals(91980.0, resultado.getTotalPagado());
        assertEquals("TARJETA", resultado.getMetodoPago());
        verify(pagoRepository, times(1)).save(any(Pago.class));
    }

    // --- TEST 5: actualizar pago existente ---
    @Test
    void actualizar_cuandoExiste_debeActualizarYRetornarPago() {
        // GIVEN
        when(pagoRepository.findById(1L)).thenReturn(Optional.of(pago1));
        when(pagoRepository.save(any(Pago.class))).thenReturn(pago1);

        PagoRequestDTO updateDTO = new PagoRequestDTO();
        updateDTO.setProductoId(1L);
        updateDTO.setCantidad(3);
        updateDTO.setMetodoPago("DEBITO");

        // WHEN
        PagoResponseDTO resultado = pagoService.actualizar(1L, updateDTO);

        // THEN
        assertNotNull(resultado);
        verify(pagoRepository, times(1)).findById(1L);
        verify(pagoRepository, times(1)).save(any(Pago.class));
    }

    // --- TEST 6: actualizar pago que NO existe lanza excepción ---
    @Test
    void actualizar_cuandoNoExiste_debeLanzarExcepcion() {
        // GIVEN
        when(pagoRepository.findById(99L)).thenReturn(Optional.empty());

        PagoRequestDTO updateDTO = new PagoRequestDTO();
        updateDTO.setProductoId(1L);
        updateDTO.setCantidad(1);
        updateDTO.setMetodoPago("EFECTIVO");

        // WHEN / THEN
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
            pagoService.actualizar(99L, updateDTO)
        );
        assertTrue(ex.getMessage().contains("99"));
    }

    // --- TEST 7: eliminar pago existente ---
    @Test
    void eliminar_cuandoExiste_debeEliminarSinError() {
        // GIVEN
        when(pagoRepository.existsById(1L)).thenReturn(true);
        doNothing().when(pagoRepository).deleteById(1L);

        // WHEN
        assertDoesNotThrow(() -> pagoService.eliminar(1L));

        // THEN
        verify(pagoRepository, times(1)).deleteById(1L);
    }

    // --- TEST 8: eliminar pago que NO existe lanza excepción ---
    @Test
    void eliminar_cuandoNoExiste_debeLanzarExcepcion() {
        // GIVEN
        when(pagoRepository.existsById(99L)).thenReturn(false);

        // WHEN / THEN
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
            pagoService.eliminar(99L)
        );
        assertTrue(ex.getMessage().contains("99"));
    }
}