package emprendelink.rest;

import emprendelink.dto.PublicacionDTO;
import emprendelink.model.Publicacion;
import emprendelink.service.PublicacionService;
import emprendelink.web.rest.error.ApiBusinessException;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Path("/publicaciones")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PublicacionResource {

    @Inject
    private PublicacionService publicacionService;

    @GET
    public Response obtenerTodasLasPublicaciones(
            @QueryParam("texto") String texto,
            @QueryParam("categoria") String categoria,
            @QueryParam("emprendimiento") String emprendimiento) {

        Integer idCategoria = validarFiltroId(
                categoria, "categoria");

        Integer idEmprendimiento = validarFiltroId(
                emprendimiento, "emprendimiento");

        if (texto != null && texto.length() > 150) {
            throw ApiBusinessException.badRequest(
                    "El texto de búsqueda no puede superar 150 caracteres.");
        }

        String textoNormalizado = normalizarTexto(texto);

        List<PublicacionDTO> lista = publicacionService
                .listarActivas(idCategoria, idEmprendimiento)
                .stream()
                .filter(p -> coincideTexto(p, textoNormalizado))
                .map(this::convertirAPublicacionDTO)
                .toList();

        return Response.ok(lista).build();
    }

    @GET
    @Path("/{id}")
    public Response obtenerPublicacionPorId(
            @PathParam("id") String id) {

        Integer idPublicacion = validarId(id, "publicación");

        Publicacion publicacion =
                publicacionService.buscarActivaPorId(idPublicacion);

        if (publicacion == null) {
            throw ApiBusinessException.notFound(
                    "Publicación no encontrada.");
        }

        return Response.ok(
                convertirAPublicacionDTO(publicacion)
        ).build();
    }

    private boolean coincideTexto(
            Publicacion publicacion, String texto) {

        if (texto.isEmpty()) {
            return true;
        }

        return normalizarTexto(publicacion.getNombre())
                .contains(texto)
                || normalizarTexto(publicacion.getDescripcion())
                .contains(texto);
    }

    private String normalizarTexto(String texto) {

        if (texto == null) {
            return "";
        }

        return Normalizer.normalize(
                        texto.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    private Integer validarFiltroId(
            String valor, String campo) {

        if (valor == null) {
            return null;
        }

        return validarId(valor, campo);
    }

    private Integer validarId(
            String valor, String campo) {

        try {
            int id = Integer.parseInt(valor);

            if (id <= 0) {
                throw new NumberFormatException();
            }

            return id;

        } catch (NumberFormatException e) {
            throw ApiBusinessException.badRequest(
                    "El identificador de " + campo
                            + " debe ser un entero positivo.");
        }
    }

    private PublicacionDTO convertirAPublicacionDTO(
            Publicacion p) {

        PublicacionDTO dto = new PublicacionDTO();

        dto.setId(Long.valueOf(p.getIdPublicacion()));
        dto.setTitulo(p.getNombre());
        dto.setPrecio(p.getPrecio());
        dto.setStock(p.getStock());

        if (p.getEmprendimiento() != null) {
            dto.setEmprendimientoId(
                    Long.valueOf(
                            p.getEmprendimiento().getIdEmprendimiento()
                    )
            );
        }

        return dto;
    }
}
