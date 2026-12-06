# Manual técnico · Sprint IV

1. Seleccionar la rama o el SHA de integración. Ejecutar `mvn -B clean verify` con JDK 25. El WAR queda en `target/emprendelink.war`. Consultar `target/surefire-reports`.
2. Crear una instancia limpia de MySQL 8.4 para QA. Aplicar `database/schema.sql` y después `database/seed.sql`. El script de esquema reemplaza la base del proyecto, por lo que debe usarse en una instancia descartable o según el procedimiento de migración del equipo.
3. Instalar Connector/J en el dominio GlassFish 8. Configurar el pool `EmprendeLinkPool` y el recurso JNDI `jdbc/EmprendeLinkDS`. Confirmar la conectividad con `asadmin ping-connection-pool EmprendeLinkPool`.
4. Desplegar el WAR con contexto `emprendelink`. Comprobar `/login.xhtml`, `/api/v1/health` y `/cliente-rest/index.html` bajo ese contexto. En un entorno compartido usar HTTPS y cuentas de pruebas dedicadas.
5. Spring Context 7.0.11 administra las políticas de seguridad y errores. GlassFish conserva CDI, JSF, JAX-RS, EclipseLink/JPA y JTA. Consultar `docs/SPRING-FASE4.md`, `docs/API.md` y `docs/ROLES-PERMISOS.md` del candidato.
6. Si falla el arranque, verificar el JDK, los puertos, el JNDI y el log del dominio. Si la API inicia pero el catálogo falla, verificar el pool y la carga de datos. Registrar el SHA, la fecha y el entorno de cada prueba.

