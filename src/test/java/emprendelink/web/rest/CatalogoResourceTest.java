package emprendelink.web.rest;

import emprendelink.dto.EmprendimientoDTO;
import emprendelink.dto.PublicacionDTO;
import emprendelink.model.Categoria;
import emprendelink.model.Emprendimiento;
import emprendelink.model.Publicacion;
import emprendelink.model.enums.TipoPublicacion;
import emprendelink.rest.EmprendimientoResource;
import emprendelink.rest.PublicacionResource;
import emprendelink.service.EmprendimientoService;
import emprendelink.service.PublicacionService;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CatalogoResourceTest {

    private PublicacionResource publicacionResource;
    private EmprendimientoResource emprendimientoResource;

    private List<Publicacion> publicaciones;
    private List<Emprendimiento> emprendimientos;

    private Integer categoriaRecibida;
    private Integer emprendimientoRecibido;

    @BeforeEach
    void preparar() throws Exception {

        Emprendimiento negocio1 =
                crearEmprendimiento(10, "Café Artesanal");

        Emprendimiento negocio2 =
                crearEmprendimiento(11, "Tienda Creativa");

        emprendimientos = List.of(negocio1, negocio2);

        Categoria alimentos =
                new Categoria(20, "Alimentos", "Comida", true);

        Categoria accesorios =
                new Categoria(21, "Accesorios", "Artículos", true);

        publicaciones = List.of(
                crearPublicacion(
                        30, negocio1, alimentos,
                        "Café Premium", "Café salvadoreño"
                ),
                crearPublicacion(
                        31, negocio1, alimentos,
                        "Pan artesanal", "Pan recién horneado"
                ),
                crearPublicacion(
                        32, negocio2, accesorios,
                        "Taza personalizada", "Ideal para café"
                )
        );

        PublicacionService servicioPublicaciones =
                (PublicacionService) Proxy.newProxyInstance(
                        getClass().getClassLoader(),
                        new Class<?>[]{PublicacionService.class},
                        (proxy, metodo, args) -> {

                            switch (metodo.getName()) {

                                case "listarActivas":

                                    if (args == null || args.length == 0) {
                                        return publicaciones;
                                    }

                                    categoriaRecibida = (Integer) args[0];
                                    emprendimientoRecibido = (Integer) args[1];

                                    return publicaciones.stream()
                                            .filter(p ->
                                                    categoriaRecibida == null
                                                            || categoriaRecibida.equals(
                                                            p.getCategoria()
                                                                    .getIdCategoria()
                                                    )
                                            )
                                            .filter(p ->
                                                    emprendimientoRecibido == null
                                                            || emprendimientoRecibido.equals(
                                                            p.getEmprendimiento()
                                                                    .getIdEmprendimiento()
                                                    )
                                            )
                                            .toList();

                                case "buscarActivaPorId":

                                    return publicaciones.stream()
                                            .filter(p ->
                                                    p.getIdPublicacion()
                                                            .equals(args[0])
                                            )
                                            .findFirst()
                                            .orElse(null);

                                default:
                                    throw new UnsupportedOperationException(
                                            metodo.getName()
                                    );
                            }
                        }
                );

        EmprendimientoService servicioEmprendimientos =
                (EmprendimientoService) Proxy.newProxyInstance(
                        getClass().getClassLoader(),
                        new Class<?>[]{EmprendimientoService.class},
                        (proxy, metodo, args) -> {

                            switch (metodo.getName()) {

                                case "listarActivos":
                                    return emprendimientos;

                                case "buscarActivoPorId":

                                    return emprendimientos.stream()
                                            .filter(e ->
                                                    e.getIdEmprendimiento()
                                                            .equals(args[0])
                                            )
                                            .findFirst()
                                            .orElse(null);

                                default:
                                    throw new UnsupportedOperationException(
                                            metodo.getName()
                                    );
                            }
                        }
                );

        publicacionResource = new PublicacionResource();

        asignar(
                publicacionResource,
                "publicacionService",
                servicioPublicaciones
        );

        emprendimientoResource = new EmprendimientoResource();

        asignar(
                emprendimientoResource,
                "emprendimientoService",
                servicioEmprendimientos
        );

        asignar(
                emprendimientoResource,
                "publicacionService",
                servicioPublicaciones
        );
    }

    @Test
    void listarPublicacionesDevuelve200() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(null, null, null);

        assertEquals(200, respuesta.getStatus());
        assertEquals(3, lista(respuesta).size());
    }

    @Test
    void buscarPorNombreIgnoraMayusculasYTildes() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        "CAFE PREMIUM", null, null
                );

        assertEquals(200, respuesta.getStatus());
        assertEquals(1, lista(respuesta).size());

        PublicacionDTO dto =
                (PublicacionDTO) lista(respuesta).get(0);

        assertEquals("Café Premium", dto.getTitulo());
    }

    @Test
    void buscarPorDescripcionDevuelveCoincidencias() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        "salvadoreno", null, null
                );

        assertEquals(200, respuesta.getStatus());
        assertEquals(1, lista(respuesta).size());

        PublicacionDTO dto =
                (PublicacionDTO) lista(respuesta).get(0);

        assertEquals(30L, dto.getId());
    }

    @Test
    void buscarPorTextoSinCoincidenciasDevuelveListaVacia() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        "computadora", null, null
                );

        assertEquals(200, respuesta.getStatus());
        assertTrue(lista(respuesta).isEmpty());
    }

    @Test
    void buscarConTextoVacioDevuelveTodas() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        "   ", null, null
                );

        assertEquals(200, respuesta.getStatus());
        assertEquals(3, lista(respuesta).size());
    }

    @Test
    void filtrarPorCategoriaDevuelveCoincidencias() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        null, "20", null
                );

        assertEquals(200, respuesta.getStatus());
        assertEquals(2, lista(respuesta).size());
        assertEquals(20, categoriaRecibida);
        assertNull(emprendimientoRecibido);
    }

    @Test
    void filtrarPorEmprendimientoDevuelveCoincidencias() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        null, null, "11"
                );

        assertEquals(200, respuesta.getStatus());
        assertEquals(1, lista(respuesta).size());
        assertEquals(11, emprendimientoRecibido);
    }

    @Test
    void combinarLosTresFiltrosDevuelveCoincidencias() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        "cafe", "20", "10"
                );

        assertEquals(200, respuesta.getStatus());
        assertEquals(1, lista(respuesta).size());
        assertEquals(20, categoriaRecibida);
        assertEquals(10, emprendimientoRecibido);

        PublicacionDTO dto =
                (PublicacionDTO) lista(respuesta).get(0);

        assertEquals(30L, dto.getId());
    }

    @Test
    void combinarFiltrosSinCoincidenciasDevuelveListaVacia() {

        Response respuesta = publicacionResource
                .obtenerTodasLasPublicaciones(
                        null, "21", "10"
                );

        assertEquals(200, respuesta.getStatus());
        assertTrue(lista(respuesta).isEmpty());
    }

    @Test
    void categoriaInvalidaDevuelve400() {

        assertEquals(400, codigo(() ->
                publicacionResource.obtenerTodasLasPublicaciones(
                        null, "abc", null
                )
        ));

        assertEquals(400, codigo(() ->
                publicacionResource.obtenerTodasLasPublicaciones(
                        null, "0", null
                )
        ));

        assertEquals(400, codigo(() ->
                publicacionResource.obtenerTodasLasPublicaciones(
                        null, "-1", null
                )
        ));
    }

    @Test
    void emprendimientoInvalidoComoFiltroDevuelve400() {

        assertEquals(400, codigo(() ->
                publicacionResource.obtenerTodasLasPublicaciones(
                        null, null, "abc"
                )
        ));

        assertEquals(400, codigo(() ->
                publicacionResource.obtenerTodasLasPublicaciones(
                        null, null, "-10"
                )
        ));
    }

    @Test
    void textoDemasiadoLargoDevuelve400() {

        assertEquals(400, codigo(() ->
                publicacionResource.obtenerTodasLasPublicaciones(
                        "a".repeat(151), null, null
                )
        ));
    }

    @Test
    void obtenerPublicacionExistenteDevuelve200() {

        Response respuesta = publicacionResource
                .obtenerPublicacionPorId("30");

        assertEquals(200, respuesta.getStatus());

        PublicacionDTO dto =
                (PublicacionDTO) respuesta.getEntity();

        assertEquals(30L, dto.getId());
        assertEquals("Café Premium", dto.getTitulo());
        assertEquals(new BigDecimal("10.00"), dto.getPrecio());
        assertEquals(5, dto.getStock());
        assertEquals(10L, dto.getEmprendimientoId());
    }

    @Test
    void obtenerPublicacionInexistenteDevuelve404() {

        assertEquals(404, codigo(() ->
                publicacionResource.obtenerPublicacionPorId("999")
        ));
    }

    @Test
    void obtenerPublicacionConIdInvalidoDevuelve400() {

        for (String id : List.of("abc", "0", "-1", "999999999999")) {

            assertEquals(400, codigo(() ->
                    publicacionResource.obtenerPublicacionPorId(id)
            ));
        }
    }

    @Test
    void listarEmprendimientosDevuelve200() {

        Response respuesta =
                emprendimientoResource.obtenerEmprendimientos();

        assertEquals(200, respuesta.getStatus());
        assertEquals(2, lista(respuesta).size());
    }

    @Test
    void obtenerEmprendimientoExistenteDevuelve200() {

        Response respuesta = emprendimientoResource
                .obtenerEmprendimientoPorId("10");

        assertEquals(200, respuesta.getStatus());

        EmprendimientoDTO dto =
                (EmprendimientoDTO) respuesta.getEntity();

        assertEquals(10L, dto.getId());
        assertEquals("Café Artesanal", dto.getNombre());
    }

    @Test
    void obtenerEmprendimientoInexistenteDevuelve404() {

        assertEquals(404, codigo(() ->
                emprendimientoResource.obtenerEmprendimientoPorId("999")
        ));
    }

    @Test
    void obtenerEmprendimientoConIdInvalidoDevuelve400() {

        for (String id : List.of("abc", "0", "-5")) {

            assertEquals(400, codigo(() ->
                    emprendimientoResource.obtenerEmprendimientoPorId(id)
            ));
        }
    }

    @Test
    void listarPublicacionesDeEmprendimientoDevuelve200() {

        Response respuesta = emprendimientoResource
                .obtenerPublicacionesDeEmprendimiento("10");

        assertEquals(200, respuesta.getStatus());
        assertEquals(2, lista(respuesta).size());
        assertEquals(10, emprendimientoRecibido);
        assertNull(categoriaRecibida);
    }

    @Test
    void listarPublicacionesDeEmprendimientoInexistenteDevuelve404() {

        assertEquals(404, codigo(() ->
                emprendimientoResource
                        .obtenerPublicacionesDeEmprendimiento("999")
        ));
    }

    @Test
    void listarPublicacionesDeEmprendimientoConIdInvalidoDevuelve400() {

        assertEquals(400, codigo(() ->
                emprendimientoResource
                        .obtenerPublicacionesDeEmprendimiento("abc")
        ));
    }

    @Test
    void emprendimientoSinPublicacionesDevuelveListaVacia() {

        emprendimientos = List.of(
                crearEmprendimiento(99, "Negocio sin publicaciones")
        );

        Response respuesta = emprendimientoResource
                .obtenerPublicacionesDeEmprendimiento("99");

        assertEquals(200, respuesta.getStatus());
        assertTrue(lista(respuesta).isEmpty());
    }

    private static List<?> lista(Response respuesta) {

        return (List<?>) respuesta.getEntity();
    }

    private static int codigo(Executable accion) {

        WebApplicationException error =
                assertThrows(WebApplicationException.class, accion);

        return error.getResponse().getStatus();
    }

    private static void asignar(
            Object destino,
            String campo,
            Object valor) throws Exception {

        Field atributo =
                destino.getClass().getDeclaredField(campo);

        atributo.setAccessible(true);
        atributo.set(destino, valor);
    }

    private static Emprendimiento crearEmprendimiento(
            Integer id,
            String nombre) {

        Emprendimiento emprendimiento = new Emprendimiento();

        emprendimiento.setIdEmprendimiento(id);
        emprendimiento.setNombre(nombre);

        return emprendimiento;
    }

    private static Publicacion crearPublicacion(
            Integer id,
            Emprendimiento emprendimiento,
            Categoria categoria,
            String nombre,
            String descripcion) {

        return new Publicacion(
                id,
                emprendimiento,
                categoria,
                TipoPublicacion.PRODUCTO,
                nombre,
                descripcion,
                new BigDecimal("10.00"),
                5,
                true,
                LocalDateTime.now()
        );
    }
}
