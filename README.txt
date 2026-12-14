ExtraFlagsKuveru - proyecto fuente
Autor: _Fran19
Destino: Paper 1.21.11 / Java 21

COMPILAR
1. Instala JDK 21 y Maven.
2. Abre una terminal en la carpeta del proyecto.
3. Ejecuta: mvn clean package
4. El JAR esperado es target/ExtraFlagsKuveru.jar
5. Copia el JAR a /plugins y reinicia el servidor.

DEPENDENCIAS EN EL SERVIDOR
- Paper 1.21.11
- WorldGuard 7.0.14 (opcional; activa los mensajes de región)
- PvPManager y ByteClans aparecen como softdepend para futuras integraciones; este proyecto no llama sus APIs.

FUNCIONES INCLUIDAS
- Comandos /efk reload, /efkpvp preview|info|clear|devolver|claim, /kuverumenu y alias /efkmenu.
- Registro del último atacante directo o mediante proyectil, con ventana temporal configurable.
- Captura de inventario, armadura y mano secundaria al morir por PvP en el mundo configurado.
- Shulkers de recompensa guardadas en SQLite, reclamación pendiente si no hay espacio.
- Anti-void por umbral Y y teletransporte a destino configurable.
- Protección configurable contra causas ambientales.
- Mensajes de título al entrar en regiones WorldGuard configuradas.
- Menú principal con botón de reclamación e información.

IMPORTANTE - REVISIÓN ANTES DE PRODUCCIÓN
Este ZIP contiene un proyecto fuente funcional en desarrollo, pero no se debe considerar certificado para producción sin compilarlo y probarlo en una copia del servidor.
La protección de shulkers colocadas en el mundo depende de que Bukkit conserve el PersistentDataContainer del BlockStateMeta en el estado del bloque. Debe probarse en tu build exacta.
La orden /efkpvp devolver elimina registros pendientes del ganador y no entrega automáticamente los objetos al derrotado: requiere una implementación transaccional adicional para un sistema de devolución real.
La muerte por desconexión crea el registro de recompensa, pero la lógica de desconexión debe probarse con el plugin de combate y el orden de eventos de tu servidor.
No se implementan todavía transferencias jugador-a-jugador, historial consultable desde GUI, estadísticas, animación de menú, efectos de partículas, bloqueo de explosiones/pistones/hoppers ni una recuperación administrativa de shulkers ya colocadas.
El sistema no modifica permisos ni regiones de WorldGuard: solo consulta regiones existentes.
No uses este ZIP directamente en producción sin probarlo con cuentas de prueba y una copia de seguridad.
