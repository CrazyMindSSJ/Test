# ruta-limpia

API REST para registrar usuarios, crear solicitudes de retiro de residuos y asignarlas a camiones de la flota correspondiente a la comuna del cliente.

## Requisitos previos

- Windows 10/11 y PowerShell.
- JDK 25 instalado y disponible en `PATH`.
- Conexión a Internet la primera vez que se compilan las dependencias. Maven Wrapper descarga Maven automáticamente; no es necesario instalar Maven por separado.
- Git, si vas a clonar el repositorio.

Comprueba que Java está instalado:

```powershell
java -version
```

La versión reportada debe ser 25 o compatible con el valor `java.version` del [pom.xml](pom.xml).

## Instalación paso a paso

1. Clona o descarga el repositorio y abre una terminal PowerShell en la carpeta raíz del proyecto, donde están `pom.xml` y `mvnw.cmd`.

   ```powershell
   cd C:\ruta\al\proyecto
   ```

2. (Opcional) Da permiso de ejecución al wrapper si Windows lo requiere:

   ```powershell
   Unblock-File .\mvnw.cmd
   ```

3. Descarga las dependencias, compila y ejecuta las pruebas:

   ```powershell
   .\mvnw.cmd clean verify
   ```

4. Inicia la aplicación:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   Por defecto se activa el perfil `login-console`: la API queda disponible en `http://localhost:8080` y el menú interactivo aparece en esa terminal. Para ejecutar solo la API, sin menú, usa otra ejecución con:

   ```powershell
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=default"
   ```

5. Para cerrar la aplicación, presiona `Ctrl+C` en la terminal donde está ejecutándose.

## Uso de la consola

En el menú principal elige **Iniciar sesión** o **Registrarse como usuario**. El registro público crea una cuenta de cliente; las cuentas de conductor se administran internamente. El menú del cliente permite consultar, crear, editar y eliminar sus solicitudes. Solo se pueden editar o eliminar solicitudes propias que aún estén `PENDIENTE` y sin asignar. Al consultar una lista, presiona Enter para volver al menú. El menú del conductor permite listar solicitudes disponibles de su flota, aceptarlas, rechazarlas, revisar las asignadas y finalizar retiros.

### Cuentas para pruebas locales

Si la base está vacía, se cargan datos de muestra. Para una base ya existente, al iniciar con el perfil de consola se agregan las cuentas de prueba que falten y sus perfiles necesarios. No se sobrescriben cuentas que ya existan, por lo que pueden conservar una contraseña distinta.

| Rol | Usuario | Contraseña inicial |
| --- | --- | --- |
| Cliente | `cliente1`, `cliente2`, `cliente3` | `Cliente1234` |
| Conductor | `conductor1`, `conductor2`, `conductor3` | `Conductor1234` |
| Administración | `admin` | `Admin1234` |

Estas credenciales son solo para desarrollo local; no deben usarse en producción.

## Pruebas automatizadas

Ejecuta toda la suite:

```powershell
.\mvnw.cmd test
```

Prueba las interacciones de cliente/conductor, solicitudes, edición/eliminación pendiente y registro desde consola:

```powershell
.\mvnw.cmd "-Dtest=FlujoClienteTests" test
```

Prueba el aprovisionamiento idempotente de cuentas de demostración:

```powershell
.\mvnw.cmd "-Dtest=DemoDataInitializerTests" test
```

Ejecuta validación completa, pruebas y empaquetado:

```powershell
.\mvnw.cmd clean verify
```

La suite usa una base H2 en memoria para sus pruebas de integración; no requiere borrar ni modificar la base H2 local. Maven presenta `BUILD SUCCESS` cuando la compilación, las pruebas y el empaquetado terminan correctamente. Ante fallos, consulta el resumen de Surefire en `target\surefire-reports`.

## Contenedores y despliegue local

Docker Desktop debe estar instalado y en ejecución. Desde PowerShell, en la raíz del proyecto:

```powershell
.\scripts\create-container-secrets.ps1
docker compose up --build
```

La API queda en `http://localhost:8080`; la base PostgreSQL no publica un puerto al host. Las claves se crean en `secrets\`, quedan excluidas de Git y se montan como Docker secrets. No subas esos archivos al repositorio ni uses claves de desarrollo en producción.

Para detener el entorno:

```powershell
docker compose down
```

Los datos de PostgreSQL persisten en un volumen Docker. Para borrar también esos datos de desarrollo:

```powershell
docker compose down --volumes
```

El contenedor de la API corre como usuario sin privilegios, con filesystem de solo lectura, capacidades Linux eliminadas y `no-new-privileges`. La imagen usa etapas separadas de compilación y ejecución. El endpoint de salud público expone solo el estado general; los demás endpoints Actuator no se publican.

## Docker Swarm

En cada servidor Linux con Docker, inicializa el manager con una IP anunciable:

```sh
sh scripts/swarm/init-manager.sh <IP_MANAGER>
```

En cada worker, exporta el IP y el token entregado por el manager y ejecuta:

```sh
export SWARM_MANAGER_IP=<IP_MANAGER>
export SWARM_WORKER_TOKEN=<TOKEN_WORKER>
sh scripts/swarm/join-worker.sh
```

Para sumar otro manager, obtén el token de manager desde un manager activo con `docker swarm join-token manager -q`, expórtalo como `SWARM_MANAGER_TOKEN` y ejecuta `scripts/swarm/join-manager.sh` en el nodo nuevo. Conserva ambos tokens como credenciales; no los incluyas en scripts compartidos, logs ni Git.

Marca un nodo para alojar la base de datos persistente y despliega la stack desde el manager:

```sh
docker node update --label-add ruta_limpia_db=true <NOMBRE_NODO>
docker build --tag ruta-limpia:latest .
docker stack deploy --with-registry-auth -c docker-stack.yml ruta-limpia
docker service ls
docker service scale ruta-limpia_api=3
```

Antes del despliegue, copia `secrets\db_password.txt` y `secrets\jwt_secret.txt` al manager de forma segura. La stack escala la API a dos réplicas y mantiene PostgreSQL en una sola réplica con volumen persistente; no compartas el volumen de PostgreSQL entre nodos. Para AWS, usa `docker-stack-aws.yml` con la URL privada de RDS, crea los secretos Docker a partir de los valores correspondientes de Secrets Manager y limita el puerto 8080 a las conexiones del NLB interno.

## Seguridad y CI/CD

La API requiere JWT para sus rutas protegidas, deniega por defecto rutas no declaradas y exige un secreto explícito en el perfil `container`. CORS se puede limitar con `CORS_ALLOWED_ORIGINS`. No guardes `JWT_SECRET`, contraseñas, tokens de Swarm ni credenciales de AWS en el repositorio.

El workflow de GitHub Actions en `.github/workflows/ci-cd.yml` compila y ejecuta pruebas, analiza la imagen y publica en Amazon ECR usando GitHub OIDC. Para habilitarlo, configura las variables del repositorio `AWS_ROLE_ARN`, `AWS_REGION` y `ECR_REPOSITORY_URI`; agrega `SWARM_MANAGER_INSTANCE_ID` para activar el despliegue mediante Systems Manager. El rol de GitHub necesita permisos limitados para ECR y SSM; el rol de la instancia necesita permisos de lectura de ECR y `sqs:SendMessage`. El workflow incluye una ejecución manual de infraestructura con una confirmación explícita, ya que RDS puede generar costos. Define las variables `CFN_STACK_NAME`, `VPC_ID`, `DATABASE_SUBNET_IDS`, `SWARM_SECURITY_GROUP_ID`, `VPC_LINK_ID`, `NLB_LISTENER_ARN` y `FRONTEND_ORIGIN` para usarla.

`infra\aws\template.yaml` aprovisiona ECR, RDS PostgreSQL privado, una cola SQS con dead-letter queue, una Lambda consumidora, un autorizador Lambda HS256 y un API Gateway HTTP con integración privada. Antes de desplegarlo, configura una VPC, subredes privadas, el grupo de seguridad de Swarm, un NLB interno y un VPC Link; entrega sus identificadores como parámetros del stack. El secreto JWT creado por el template debe sincronizarse de forma segura con el secreto Docker `jwt_secret`. El Gateway deja públicos solo login/registro y exige el mismo JWT en las demás rutas; limita y registra solicitudes sin guardar encabezados de autorización. Crear RDS u otros recursos AWS puede generar costos; este repositorio no ejecuta el despliegue automáticamente.

Para empaquetar y desplegar el template, instala AWS SAM CLI y ejecuta `sam build --template-file infra/aws/template.yaml` seguido de `sam deploy --guided`. En el manager Swarm, con un perfil AWS limitado a leer esos dos secretos, crea los secretos Docker una sola vez:

```sh
export JWT_SECRET_ARN=<salida-JwtSigningSecretArn>
export DATABASE_CREDENTIALS_SECRET_ARN=<salida-DatabaseCredentialsSecretArn>
sh scripts/swarm/create-aws-secrets.sh
```

Adjunta la política de salida SQS `SwarmSendQueuePolicyArn` al rol de instancia del clúster. Despliega inicialmente `docker-stack-aws.yml` con `IMAGE_NAME`, `DB_URL`, `DB_USERNAME`, `AWS_SQS_SOLICITUDES_QUEUE_URL` y `CORS_ALLOWED_ORIGINS` definidos en el entorno del manager:

```sh
docker stack deploy --with-registry-auth -c docker-stack-aws.yml ruta-limpia
```

Configura `DB_URL` con el endpoint privado de RDS y TLS (`sslmode=verify-full`, junto con la CA de RDS instalada en el runtime). Configura el grupo de seguridad del clúster para aceptar el puerto 8080 solo desde el NLB. La integración usa un JWT HMAC compartido entre el servicio y el autorizador; conserva su ARN/valor en Secrets Manager y nunca lo copies a GitHub variables o al YAML.

## Prueba manual de la consola

1. Ejecuta `.\mvnw.cmd spring-boot:run`.
2. Inicia sesión como `cliente1` con la contraseña `Cliente1234`.
3. Lista las solicitudes y presiona Enter cuando aparezca el mensaje de espera.
4. Crea una solicitud seleccionando tipo de residuo y peso.
5. Prueba editarla o eliminarla por su identificador mientras permanezca pendiente.
6. Cierra la sesión e inicia como `conductor1` con `Conductor1234`.
7. Lista las solicitudes disponibles, acepta una y verifica que aparezca entre las asignadas. También puedes probar rechazar otra solicitud pendiente y finalizar una que hayas aceptado.

Tipos de residuo disponibles: `ESCOMBRO`, `BASURA` y `RECICLABLE`.

## Prueba manual de la API

La aplicación ofrece endpoints REST bajo `/api`. Usa una terminal PowerShell aparte mientras la API está ejecutándose. Los endpoints protegidos requieren el token JWT devuelto por el login en el encabezado `Authorization: Bearer`.

### 1. Autenticarse como cliente

```powershell
$login = Invoke-RestMethod `
  -Method Post `
  -Uri http://localhost:8080/api/auth/login `
  -ContentType "application/json" `
  -Body (@{ username = "cliente1"; password = "Cliente1234" } | ConvertTo-Json)

$clienteHeaders = @{ Authorization = "Bearer $($login.token)" }
```

### 2. Crear y listar una solicitud

```powershell
$solicitud = Invoke-RestMethod `
  -Method Post `
  -Uri http://localhost:8080/api/solicitudes `
  -Headers $clienteHeaders `
  -ContentType "application/json" `
  -Body (@{ tipoBasura = "RECICLABLE"; pesoKg = 100 } | ConvertTo-Json)

Invoke-RestMethod `
  -Method Get `
  -Uri http://localhost:8080/api/solicitudes/mias `
  -Headers $clienteHeaders
```

Guarda el identificador de la respuesta de creación:

```powershell
$id = $solicitud.id
```

### 3. Editar o eliminar mientras esté pendiente

```powershell
Invoke-RestMethod `
  -Method Put `
  -Uri "http://localhost:8080/api/solicitudes/$id" `
  -Headers $clienteHeaders `
  -ContentType "application/json" `
  -Body (@{ tipoBasura = "BASURA"; pesoKg = 150 } | ConvertTo-Json)

Invoke-RestMethod `
  -Method Delete `
  -Uri "http://localhost:8080/api/solicitudes/$id" `
  -Headers $clienteHeaders
```

### 4. Probar el flujo de conductor

```powershell
$loginConductor = Invoke-RestMethod `
  -Method Post `
  -Uri http://localhost:8080/api/auth/login `
  -ContentType "application/json" `
  -Body (@{ username = "conductor1"; password = "Conductor1234" } | ConvertTo-Json)

$conductorHeaders = @{ Authorization = "Bearer $($loginConductor.token)" }

Invoke-RestMethod `
  -Method Get `
  -Uri http://localhost:8080/api/solicitudes/disponibles `
  -Headers $conductorHeaders
```

Con el identificador de una solicitud disponible, usa `POST /api/solicitudes/{id}/aceptar` para asignarla, `POST /api/solicitudes/{id}/rechazar` para rechazarla o `POST /api/solicitudes/{id}/completar` para finalizar una asignada. Consulta `GET /api/solicitudes/asignadas` para verificar asignaciones. No es posible aceptar, rechazar o completar solicitudes que no cumplan el estado requerido.

### Endpoints principales

| Método | Endpoint | Acceso/uso |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Registro público de cliente |
| `POST` | `/api/auth/login` | Iniciar sesión y recibir token JWT |
| `POST` | `/api/solicitudes` | Crear solicitud (cliente) |
| `GET` | `/api/solicitudes/mias` | Listar solicitudes propias |
| `PUT`, `DELETE` | `/api/solicitudes/{id}` | Editar o eliminar solicitud propia pendiente |
| `GET` | `/api/solicitudes/disponibles` | Listar solicitudes para conductor |
| `GET` | `/api/solicitudes/asignadas` | Listar solicitudes del camión del conductor |
| `POST` | `/api/solicitudes/{id}/aceptar` | Aceptar solicitud |
| `POST` | `/api/solicitudes/{id}/rechazar` | Rechazar solicitud |
| `POST` | `/api/solicitudes/{id}/completar` | Finalizar solicitud asignada |
| `GET` | `/api/flotas` | Listar flotas |

El registro requiere `username`, `password`, `rut`, `nombre`, `apellido`, `edad`, `comuna`, `calle` y `numCalle`. Las solicitudes requieren `tipoBasura` y `pesoKg`.

## Datos y configuración

La base H2 local se almacena en `data/productos-v2.mv.db`; la aplicación no cambia su ubicación al iniciar. La configuración de conexión, perfil predeterminado y JWT está en `src/main/resources/application.properties`. En producción, configura `JWT_SECRET` mediante el entorno y no uses las credenciales de demostración.

## Arquitectura

El proyecto usa las capas `controller`, `service`, `repository` y `model`. Los controladores implementan endpoints REST y validan entradas; los servicios mantienen reglas de negocio; Spring Data JPA implementa la persistencia; y las entidades mapean las tablas y relaciones. La seguridad JWT está en `security`, los DTO en `dto` y el menú de terminal en `console`. La aplicación usa Spring Boot, Java 25 y Maven Wrapper.
