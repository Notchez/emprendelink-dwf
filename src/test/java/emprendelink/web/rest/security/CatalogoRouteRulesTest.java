package emprendelink.web.rest.security;

import emprendelink.spring.security.RouteRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CatalogoRouteRulesTest {

    private final RouteRules reglas = new RouteRules();

    @Test
    void permiteConsultarPublicacionConIdValido() {
        assertTrue(reglas.publicApi(
                "GET", "publicaciones/1"));
    }

    @Test
    void permiteValidarPublicacionConIdInvalido() {
        assertTrue(reglas.publicApi(
                "GET", "publicaciones/abc"));
    }

    @Test
    void permiteValidarEmprendimientoConIdInvalido() {
        assertTrue(reglas.publicApi(
                "GET", "emprendimientos/abc"));
    }

    @Test
    void permiteValidarPublicacionesDeEmprendimientoInvalido() {
        assertTrue(reglas.publicApi(
                "GET", "emprendimientos/abc/publicaciones"));
    }

    @Test
    void permiteMetodoHeadEnCatalogo() {
        assertTrue(reglas.publicApi(
                "HEAD", "publicaciones/abc"));

        assertTrue(reglas.publicApi(
                "HEAD", "emprendimientos/abc"));
    }

    @Test
    void noPermiteCrearPublicacionesSinAutorizacion() {
        assertFalse(reglas.allowedApi(
                "POST", "publicaciones", null));
    }

    @Test
    void noPermiteModificarPublicacionesSinAutorizacion() {
        assertFalse(reglas.allowedApi(
                "PUT", "publicaciones/1", null));
    }

    @Test
    void noPermiteEliminarPublicacionesSinAutorizacion() {
        assertFalse(reglas.allowedApi(
                "DELETE", "publicaciones/1", null));
    }

    @Test
    void noPermiteConsultarRutasInternas() {
        assertFalse(reglas.publicApi(
                "GET", "publicaciones/10/interno"));

        assertFalse(reglas.publicApi(
                "GET", "emprendimientos/10/interno"));
    }

    @Test
    void mantieneProtegidasLasRutasPrivadas() {
        assertFalse(reglas.allowedApi(
                "GET", "pedidos", null));

        assertFalse(reglas.allowedApi(
                "GET", "auth/me", null));

        assertFalse(reglas.allowedApi(
                "POST", "pedidos/checkout", null));
    }
}
