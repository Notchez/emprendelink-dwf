package emprendelink.service;

import emprendelink.dao.CategoriaDAO;
import emprendelink.dao.EmprendimientoDAO;
import emprendelink.dao.PublicacionDAO;
import emprendelink.dao.UsuarioDAO;
import emprendelink.model.Categoria;
import emprendelink.model.Emprendimiento;
import emprendelink.model.Plan;
import emprendelink.model.Publicacion;
import emprendelink.model.Rol;
import emprendelink.model.Usuario;
import emprendelink.model.enums.TipoPublicacion;
import emprendelink.model.enums.TipoRol;
import emprendelink.service.impl.PublicacionServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PublicacionCatalogoServiceTest {

    private PublicacionServiceImpl servicio;

    private final List<Publicacion> publicaciones =
            new ArrayList<>();

    private String consultaEjecutada;

    @BeforeEach
    void preparar() {

        publicaciones.clear();
        consultaEjecutada = null;

        PublicacionDAO publicacionDAO =
                (PublicacionDAO) Proxy.newProxyInstance(
                        PublicacionDAO.class.getClassLoader(),
                        new Class<?>[]{PublicacionDAO.class},
                        (objeto, metodo, argumentos) -> {

                            consultaEjecutada = metodo.getName();

                            return switch (metodo.getName()) {

                                case "listarTodos" ->
                                        new ArrayList<>(publicaciones);

                                case "listarPorCategoria" ->
                                        publicaciones.stream()
                                                .filter(p ->
                                                        p.getCategoria()
                                                                .getIdCategoria()
                                                                .equals(argumentos[0]))
                                                .toList();

                                case "listarPorEmprendimiento" ->
                                        publicaciones.stream()
                                                .filter(p ->
                                                        p.getEmprendimiento()
                                                                .getIdEmprendimiento()
                                                                .equals(argumentos[0]))
                                                .toList();

                                case "buscarPorId" ->
                                        publicaciones.stream()
                                                .filter(p ->
                                                        p.getIdPublicacion()
                                                                .equals(argumentos[0]))
                                                .findFirst();

                                default ->
                                        throw new UnsupportedOperationException(
                                                metodo.getName());
                            };
                        }
                );

        servicio = new PublicacionServiceImpl(
                publicacionDAO,
                daoNoUtilizado(EmprendimientoDAO.class),
                daoNoUtilizado(CategoriaDAO.class),
                daoNoUtilizado(UsuarioDAO.class)
        );

        Usuario propietarioActivo = crearUsuario(1, true);
        Usuario propietarioInactivo = crearUsuario(2, false);

        Emprendimiento negocioActivo =
                crearEmprendimiento(10, propietarioActivo, true);

        Emprendimiento otroNegocio =
                crearEmprendimiento(11, propietarioActivo, true);

        Emprendimiento negocioInactivo =
                crearEmprendimiento(12, propietarioActivo, false);

        Emprendimiento negocioPropietarioInactivo =
                crearEmprendimiento(13, propietarioInactivo, true);

        Categoria categoriaActiva =
                crearCategoria(20, true);

        Categoria otraCategoria =
                crearCategoria(21, true);

        Categoria categoriaInactiva =
                crearCategoria(22, false);

        publicaciones.add(crearPublicacion(
                30, negocioActivo, categoriaActiva, true));

        publicaciones.add(crearPublicacion(
                31, negocioActivo, categoriaActiva, false));

        publicaciones.add(crearPublicacion(
                32, negocioActivo, categoriaInactiva, true));

        publicaciones.add(crearPublicacion(
                33, negocioInactivo, categoriaActiva, true));

        publicaciones.add(crearPublicacion(
                34, negocioPropietarioInactivo, categoriaActiva, true));

        publicaciones.add(crearPublicacion(
                35, negocioActivo, otraCategoria, true));

        publicaciones.add(crearPublicacion(
                36, otroNegocio, categoriaActiva, true));
    }

    @Test
    void listaUnicamentePublicacionesVisibles() {

        List<Publicacion> resultado =
                servicio.listarActivas();

        assertEquals(
                List.of(30, 35, 36),
                obtenerIds(resultado)
        );

        assertEquals("listarTodos", consultaEjecutada);
    }

    @Test
    void excluyePublicacionesInactivas() {

        assertFalse(
                obtenerIds(servicio.listarActivas())
                        .contains(31)
        );
    }

    @Test
    void excluyePublicacionesDeCategoriasInactivas() {

        assertFalse(
                obtenerIds(servicio.listarActivas())
                        .contains(32)
        );
    }

    @Test
    void excluyePublicacionesDeEmprendimientosInactivos() {

        assertFalse(
                obtenerIds(servicio.listarActivas())
                        .contains(33)
        );
    }

    @Test
    void excluyePublicacionesDePropietariosInactivos() {

        assertFalse(
                obtenerIds(servicio.listarActivas())
                        .contains(34)
        );
    }

    @Test
    void utilizaConsultaOptimizadaPorCategoria() {

        List<Publicacion> resultado =
                servicio.listarActivas(20, null);

        assertEquals(
                List.of(30, 36),
                obtenerIds(resultado)
        );

        assertEquals(
                "listarPorCategoria",
                consultaEjecutada
        );
    }

    @Test
    void utilizaConsultaOptimizadaPorEmprendimiento() {

        List<Publicacion> resultado =
                servicio.listarActivas(null, 10);

        assertEquals(
                List.of(30, 35),
                obtenerIds(resultado)
        );

        assertEquals(
                "listarPorEmprendimiento",
                consultaEjecutada
        );
    }

    @Test
    void combinaFiltrosDeCategoriaYEmprendimiento() {

        List<Publicacion> resultado =
                servicio.listarActivas(20, 10);

        assertEquals(
                List.of(30),
                obtenerIds(resultado)
        );

        assertEquals(
                "listarPorEmprendimiento",
                consultaEjecutada
        );
    }

    @Test
    void devuelveListaVaciaCuandoNoHayCoincidencias() {

        assertTrue(
                servicio.listarActivas(999, 10)
                        .isEmpty()
        );
    }

    @Test
    void devuelveListaVaciaParaCategoriaInactiva() {

        assertTrue(
                servicio.listarActivas(22, null)
                        .isEmpty()
        );
    }

    @Test
    void devuelveListaVaciaParaEmprendimientoInactivo() {

        assertTrue(
                servicio.listarActivas(null, 12)
                        .isEmpty()
        );
    }

    @Test
    void permiteConsultarDetalleDePublicacionVisible() {

        Publicacion resultado =
                servicio.buscarActivaPorId(30);

        assertNotNull(resultado);

        assertEquals(
                30,
                resultado.getIdPublicacion()
        );
    }

    @Test
    void impideConsultarDetallesDePublicacionesNoVisibles() {

        assertNull(servicio.buscarActivaPorId(31));
        assertNull(servicio.buscarActivaPorId(32));
        assertNull(servicio.buscarActivaPorId(33));
        assertNull(servicio.buscarActivaPorId(34));
    }

    @Test
    void devuelveNullParaPublicacionInexistente() {

        assertNull(
                servicio.buscarActivaPorId(999)
        );
    }

    private List<Integer> obtenerIds(
            List<Publicacion> resultado) {

        return resultado.stream()
                .map(Publicacion::getIdPublicacion)
                .toList();
    }

    private Usuario crearUsuario(
            Integer id,
            boolean activo) {

        return new Usuario(
                id,
                new Rol(2, TipoRol.ROLE_EMPRENDEDOR),
                "Usuario",
                "Prueba",
                "usuario" + id + "@test.com",
                "hash",
                "7000-0000",
                activo,
                LocalDateTime.now()
        );
    }

    private Emprendimiento crearEmprendimiento(
            Integer id,
            Usuario propietario,
            boolean activo) {

        Plan plan = new Plan(
                1,
                "Plan de prueba",
                100,
                new BigDecimal("0.07"),
                true
        );

        return new Emprendimiento(
                id,
                propietario,
                plan,
                "Emprendimiento " + id,
                "Descripción",
                "7000-0000",
                activo,
                LocalDateTime.now()
        );
    }

    private Categoria crearCategoria(
            Integer id,
            boolean activo) {

        return new Categoria(
                id,
                "Categoría " + id,
                "Descripción",
                activo
        );
    }

    private Publicacion crearPublicacion(
            Integer id,
            Emprendimiento emprendimiento,
            Categoria categoria,
            boolean activo) {

        return new Publicacion(
                id,
                emprendimiento,
                categoria,
                TipoPublicacion.PRODUCTO,
                "Producto " + id,
                "Descripción",
                new BigDecimal("10.00"),
                5,
                activo,
                LocalDateTime.now()
        );
    }

    private static <T> T daoNoUtilizado(
            Class<T> interfaz) {

        return interfaz.cast(
                Proxy.newProxyInstance(
                        interfaz.getClassLoader(),
                        new Class<?>[]{interfaz},
                        (objeto, metodo, argumentos) -> {
                            throw new UnsupportedOperationException(
                                    metodo.getName());
                        }
                )
        );
    }
}
