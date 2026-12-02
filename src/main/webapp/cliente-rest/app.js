"use strict";

function resolverApiUrl() {
    if (window.EMPRENDELINK_API_URL) {
        return String(window.EMPRENDELINK_API_URL).replace(/\/+$/, "");
    }

    const segmentos = window.location.pathname.split("/").filter(Boolean);
    const contexto = segmentos.length > 0 ? `/${segmentos[0]}` : "";
    return `${contexto}/api/v1`;
}

const API_URL = resolverApiUrl();

let csrfToken = null;
let usuarioAutenticado = false;
let publicaciones = [];
let carrito = [];

const elemento = (id) => document.getElementById(id);

function mostrarMensaje(texto, tipo = "") {
    const mensaje = elemento("mensaje-general");
    if (!mensaje) {
        return;
    }
    mensaje.textContent = texto;
    mensaje.className = tipo ? `mensaje ${tipo}` : "mensaje";
}

function obtenerLista(datos) {
    if (Array.isArray(datos)) {
        return datos;
    }

    if (datos && typeof datos === "object") {
        for (const clave of ["items", "content", "data", "resultados"]) {
            if (Array.isArray(datos[clave])) {
                return datos[clave];
            }
        }
    }

    throw new Error("La API devolvió un formato de lista inesperado.");
}

function actualizarEstadoAutenticacion(activa, token = null) {
    usuarioAutenticado = activa;
    csrfToken = activa ? token : null;

    const estadoSesion = elemento("estado-sesion");
    const formLogin = elemento("form-login");
    const btnLogout = elemento("btn-logout");

    if (estadoSesion) {
        estadoSesion.textContent = activa
            ? "Sesión iniciada."
            : "No has iniciado sesión.";
    }
    if (formLogin) {
        formLogin.hidden = activa;
    }
    if (btnLogout) {
        btnLogout.hidden = !activa;
    }
    if (!activa && elemento("lista-pedidos")) {
        elemento("lista-pedidos").replaceChildren();
    }
}

async function solicitarAPI(ruta, opciones = {}) {
    const metodo = (opciones.method || "GET").toUpperCase();

    const headers = {
        Accept: "application/json",
        ...opciones.headers
    };

    if (metodo !== "GET" && metodo !== "HEAD" && csrfToken) {
        headers["X-CSRF-Token"] = csrfToken;
    }

    let respuesta;

    try {
        respuesta = await fetch(`${API_URL}${ruta}`, {
            ...opciones,
            method: metodo,
            credentials: "same-origin",
            headers
        });
    } catch (error) {
        throw new Error(
            "No fue posible conectar con el servidor. " +
            "Comprueba que GlassFish esté ejecutándose y la URL base sea correcta."
        );
    }

    const contenido = await respuesta.text();
    let datos = null;

    if (contenido) {
        try {
            datos = JSON.parse(contenido);
        } catch {
            if (respuesta.ok) {
                throw new Error("El servidor no devolvió JSON válido.");
            }
        }
    }

    if (respuesta.status === 401 && ruta !== "/auth/login" && ruta !== "/auth/me") {
        actualizarEstadoAutenticacion(false, null);
    }

    if (!respuesta.ok) {
        const detalle = datos?.message
            || datos?.mensaje
            || datos?.error
            || `Error HTTP ${respuesta.status}`;

        const err = new Error(
            typeof detalle === "string"
                ? detalle
                : `Error HTTP ${respuesta.status}`
        );
        err.status = respuesta.status;
        throw err;
    }

    return datos;
}

async function recuperarSesion() {
    try {
        const sesion = await solicitarAPI("/auth/me");
        const token = sesion?.csrfToken || sesion?.token || "SESSION_ACTIVE";

        actualizarEstadoAutenticacion(true, token);
        await cargarPedidos();
    } catch (error) {
        actualizarEstadoAutenticacion(false, null);
    }
}

function crearTarjeta(titulo, descripcion) {
    const tarjeta = document.createElement("article");
    tarjeta.className = "tarjeta";

    const encabezado = document.createElement("h3");
    encabezado.textContent = titulo;

    const parrafo = document.createElement("p");
    parrafo.textContent = descripcion;

    tarjeta.append(encabezado, parrafo);
    return tarjeta;
}

async function cargarEmprendimientos() {
    const contenedor = elemento("lista-emprendimientos");
    const estado = elemento("estado-emprendimientos");

    contenedor.replaceChildren();
    estado.className = "";
    estado.textContent = "Cargando emprendimientos...";

    try {
        const datos = await solicitarAPI("/emprendimientos");
        const lista = obtenerLista(datos);

        if (lista.length === 0) {
            estado.textContent = "No hay emprendimientos disponibles.";
            return;
        }

        for (const negocio of lista) {
            const nombre = negocio.nombre || "Emprendimiento";
            const descripcion = negocio.descripcion || "Sin descripción";

            const tarjeta = crearTarjeta(nombre, descripcion);
            contenedor.appendChild(tarjeta);
        }

        estado.textContent = `${lista.length} emprendimiento(s) encontrado(s).`;
    } catch (error) {
        estado.textContent = error.message;
        estado.className = "error";
    }
}

async function cargarPublicaciones() {
    const contenedor = elemento("lista-publicaciones");
    const estado = elemento("estado-publicaciones");

    contenedor.replaceChildren();
    estado.className = "";
    estado.textContent = "Cargando publicaciones...";

    try {
        const datos = await solicitarAPI("/publicaciones");
        publicaciones = obtenerLista(datos);

        if (publicaciones.length === 0) {
            estado.textContent = "No hay publicaciones disponibles.";
            return;
        }

        for (const publicacion of publicaciones) {
            const nombre = publicacion.titulo
                || publicacion.nombre
                || "Publicación";

            const descripcion = publicacion.descripcion || "Sin descripción";
            const tarjeta = crearTarjeta(nombre, descripcion);

            if (publicacion.precio != null) {
                const precio = document.createElement("p");
                precio.textContent = `Precio: $${Number(publicacion.precio).toFixed(2)}`;
                tarjeta.appendChild(precio);
            }

            if (publicacion.stock != null) {
                const stockInfo = document.createElement("p");
                stockInfo.textContent = `Stock disponible: ${Number(publicacion.stock)}`;
                tarjeta.appendChild(stockInfo);
            }

            const boton = document.createElement("button");
            boton.type = "button";

            const stockNum = Number(publicacion.stock ?? 0);
            if (stockNum <= 0) {
                boton.textContent = "Agotado";
                boton.disabled = true;
            } else {
                boton.textContent = "Agregar al carrito";
                boton.addEventListener("click", () => {
                    agregarAlCarrito(publicacion);
                });
            }

            tarjeta.appendChild(boton);
            contenedor.appendChild(tarjeta);
        }

        estado.textContent = `${publicaciones.length} publicación(es) encontrada(s).`;
    } catch (error) {
        estado.textContent = error.message;
        estado.className = "error";
    }
}

function agregarAlCarrito(publicacion) {
    const id = publicacion.idPublicacion ?? publicacion.id;
    const stockMax = Number(publicacion.stock ?? Infinity);

    if (id == null) {
        mostrarMensaje(
            "Esta publicación no tiene un identificador válido.",
            "error"
        );
        return;
    }

    const existente = carrito.find((item) => item.idPublicacion === id);
    const cantidadActual = existente ? existente.cantidad : 0;

    if (cantidadActual + 1 > stockMax) {
        mostrarMensaje(
            `No puedes agregar más unidades. Stock disponible: ${stockMax}.`,
            "error"
        );
        return;
    }

    if (existente) {
        existente.cantidad++;
    } else {
        carrito.push({
            idPublicacion: id,
            cantidad: 1,
            nombre: publicacion.titulo || publicacion.nombre || "Publicación",
            precio: Number(publicacion.precio) || 0,
            stock: stockMax
        });
    }

    mostrarCarrito();
    mostrarMensaje("Publicación agregada al carrito.", "exito");
}

function mostrarCarrito() {
    const contenedor = elemento("lista-carrito");
    contenedor.replaceChildren();

    if (carrito.length === 0) {
        contenedor.textContent = "Tu carrito está vacío.";
        elemento("total-carrito").textContent = "";
        return;
    }

    let total = 0;

    carrito.forEach((item, indice) => {
        const fila = document.createElement("div");
        fila.className = "item-carrito";

        const subtotal = item.precio * item.cantidad;
        total += subtotal;

        const descripcion = document.createElement("span");
        descripcion.textContent =
            `${item.nombre} - Cantidad: ${item.cantidad} - $${subtotal.toFixed(2)} `;

        const eliminar = document.createElement("button");
        eliminar.type = "button";
        eliminar.textContent = "Eliminar";

        eliminar.addEventListener("click", () => {
            carrito.splice(indice, 1);
            mostrarCarrito();
        });

        fila.append(descripcion, eliminar);
        contenedor.appendChild(fila);
    });

    elemento("total-carrito").textContent =
        `Total estimado: $${total.toFixed(2)}`;
}

async function iniciarSesion(evento) {
    evento.preventDefault();

    const correo = elemento("correo").value.trim();
    const contrasena = elemento("contrasena").value;

    if (!correo || !contrasena) {
        mostrarMensaje("Completa correo y contraseña.", "error");
        return;
    }

    const boton = elemento("form-login").querySelector("button");
    if (boton) {
        boton.disabled = true;
    }

    try {
        const sesion = await solicitarAPI("/auth/login", {
            method: "POST",
            headers: {
                "Content-Type": "application/json"
            },
            body: JSON.stringify({ correo, contrasena })
        });

        const token = sesion?.csrfToken || sesion?.token || "SESSION_ACTIVE";
        actualizarEstadoAutenticacion(true, token);
        elemento("contrasena").value = "";

        mostrarMensaje("Inicio de sesión exitoso.", "exito");
        await cargarPedidos();
    } catch (error) {
        mostrarMensaje(`No se pudo iniciar sesión: ${error.message}`, "error");
    } finally {
        if (boton) {
            boton.disabled = false;
        }
    }
}

async function cerrarSesion() {
    try {
        await solicitarAPI("/auth/logout", {
            method: "POST"
        });
    } catch (error) {
        mostrarMensaje(error.message, "error");
    } finally {
        actualizarEstadoAutenticacion(false, null);
        mostrarMensaje("Sesión cerrada.", "exito");
    }
}

async function realizarCheckout(evento) {
    evento.preventDefault();

    if (!usuarioAutenticado) {
        mostrarMensaje(
            "Debes iniciar sesión como cliente antes de comprar.",
            "error"
        );
        return;
    }

    if (carrito.length === 0) {
        mostrarMensaje("Agrega publicaciones al carrito.", "error");
        return;
    }

    const direccionEntrega = elemento("direccion").value.trim();
    const observaciones = elemento("observaciones").value.trim();

    if (direccionEntrega.length < 5) {
        mostrarMensaje("Escribe una dirección de entrega válida.", "error");
        return;
    }

    const boton = elemento("form-checkout").querySelector("button");
    if (boton) {
        boton.disabled = true;
    }

    try {
        await solicitarAPI("/pedidos/checkout", {
            method: "POST",
            headers: {
                "Content-Type": "application/json"
            },
            body: JSON.stringify({
                items: carrito.map((item) => ({
                    idPublicacion: item.idPublicacion,
                    cantidad: item.cantidad
                })),
                direccionEntrega,
                observaciones: observaciones || null
            })
        });

        carrito = [];
        mostrarCarrito();
        elemento("form-checkout").reset();

        mostrarMensaje("¡Pedido realizado correctamente!", "exito");
        await Promise.all([cargarPedidos(), cargarPublicaciones()]);
    } catch (error) {
        mostrarMensaje(`No se pudo realizar el pedido: ${error.message}`, "error");
    } finally {
        if (boton) {
            boton.disabled = false;
        }
    }
}

async function cargarPedidos() {
    const contenedor = elemento("lista-pedidos");
    contenedor.className = "";
    contenedor.textContent = "Cargando pedidos...";

    try {
        const datos = await solicitarAPI("/pedidos");
        const pedidos = obtenerLista(datos);

        contenedor.replaceChildren();

        if (pedidos.length === 0) {
            contenedor.textContent = "No tienes pedidos registrados.";
            return;
        }

        for (const pedido of pedidos) {
            const id = pedido.idPedido ?? pedido.id ?? "Sin número";
            const estado = pedido.estado ?? "Sin estado";
            const total = pedido.total != null ? ` | Total: $${Number(pedido.total).toFixed(2)}` : "";

            const tarjeta = crearTarjeta(
                `Pedido #${id}`,
                `Estado: ${estado}${total}`
            );

            contenedor.appendChild(tarjeta);
        }
    } catch (error) {
        contenedor.replaceChildren();
        const aviso = document.createElement("p");
        aviso.className = "error";
        aviso.textContent = error.message;
        contenedor.appendChild(aviso);
    }
}

elemento("form-login")?.addEventListener("submit", iniciarSesion);
elemento("btn-logout")?.addEventListener("click", cerrarSesion);
elemento("form-checkout")?.addEventListener("submit", realizarCheckout);
elemento("btn-emprendimientos")?.addEventListener("click", cargarEmprendimientos);
elemento("btn-publicaciones")?.addEventListener("click", cargarPublicaciones);
elemento("btn-pedidos")?.addEventListener("click", cargarPedidos);

mostrarCarrito();
cargarEmprendimientos();
cargarPublicaciones();
recuperarSesion();