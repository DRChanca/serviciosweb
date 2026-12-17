package com.example.logs.controller;

import com.example.logs.dto.RegistroLogRequest;
import com.example.logs.dto.RegistroLogResponse;
import com.example.logs.model.RegistroLog;
import com.example.logs.repository.RegistroLogRepository;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/logs")
public class RegistroLogController {

    private static final int MAX_SIZE = 200;

    private final RegistroLogRepository repository;

    public RegistroLogController(RegistroLogRepository repository) {
        this.repository = repository;
    }

    @Operation(summary = "Guarda un registro enviado por otro servicio")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistroLogResponse registrar(@Valid @RequestBody RegistroLogRequest request) {
        RegistroLog registro = new RegistroLog();
        registro.setFecha(request.fecha() != null ? request.fecha() : Instant.now());
        registro.setServicio(request.servicio());
        registro.setCorrelationId(request.correlationId());
        registro.setMetodo(request.metodo());
        registro.setRuta(request.ruta());
        registro.setEstado(request.estado());
        registro.setDuracionMs(request.duracionMs());
        registro.setUsuario(request.usuario());
        registro.setRol(request.rol());
        return RegistroLogResponse.from(repository.save(registro));
    }

    @Operation(summary = "Lista registros, del más reciente al más antiguo, con filtros opcionales")
    @GetMapping
    public List<RegistroLogResponse> listar(@RequestParam(required = false) String servicio,
                                            @RequestParam(required = false) String correlationId,
                                            @RequestParam(required = false) String usuario,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "50") int size) {
        RegistroLog filtro = new RegistroLog();
        filtro.setServicio(servicio);
        filtro.setCorrelationId(correlationId);
        filtro.setUsuario(usuario);
        PageRequest pagina = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_SIZE),
                Sort.by(Sort.Direction.DESC, "fecha", "id"));
        return repository.findAll(Example.of(filtro), pagina)
                .map(RegistroLogResponse::from)
                .getContent();
    }
}
