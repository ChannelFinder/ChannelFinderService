# Channel Finder

ChannelFinder is a directory server, implemented as a REST style web service.
Its intended use is for control systems, namely the EPICS Control system.

- [Documentation](https://channelfinder.readthedocs.io/en/latest/)
- [Releases](https://github.com/ChannelFinder/ChannelFinderService/releases)
- [Docker Containers](https://github.com/ChannelFinder/ChannelFinderService/pkgs/container/channelfinderservice)

## Description

* **Motivation and Objectives**

  High level applications tend to prefer a hierarchical view of the control system name space. They group channel names
  by location or physical function. The name space of the EPICS Channel Access protocol, on the other hand, is flat. A
  good and thoroughly enforced naming convention may solve the problem of creating unique predictable names. It does not
  free every application from being configured explicitly, so that it knows all channel names it might be interested in
  beforehand.

  ChannelFinder tries to overcome this limitation by implementing a generic directory service, which applications can
  query for a list of channels that match certain conditions, such as physical functionality or location. It also
  provides mechanisms to create channel name aliases, allowing for different perspectives of the same set of channel
  names.

* **Directory Data Structure**

  Each directory entry consists of a channel `<name>`, an arbitrary set of `<properties>` (name-value pairs), and an
  arbitrary set of `<tags>` (names).

* **Basic Operation**

  An application sends an HTTP query to the service, specifying an expression that references tags, properties and their
  values, or channel names. The service returns a list of matching channels with their properties and tags, as JSON
  documents.

## Installation

ChannelFinder is a Spring Boot REST-style web service. The directory data is held in an Elasticsearch index.

### Docker Compose

For using docker containers there is a barebones [docker compose file](./compose.yml).

### Manual Installation

* Prerequisites

    * JDK 25
    * Elastic version 8.18.x
    * **For authN/authZ using LDAP:** LDAP server, e.g. OpenLDAP

#### Setup Elasticsearch

Options:

- Download and install elasticsearch (version 8.18.0)
  from [elastic.com](https://www.elastic.co) following the instructions for
  your platform.
- Install the elastic server from your distribution using a package manager.
- Run Elasticsearch in a [docker container](https://www.elastic.co/guide/en/elasticsearch/reference/current/docker.html)

#### Running

```bash
sudo apt-get install openjdk-25-jre git curl wget
sudo systemctl start elasticsearch # Or other command to run elastic search

# Replace version with the release you want
wget https://github.com/ChannelFinder/ChannelFinderService/releases/download/ChannelFinder-{version}/ChannelFinder-{version}.jar 
java -jar ChannelFinder-{version}.jar
``` 

Other installation recipes can be found
on [the wiki pages](https://github.com/ChannelFinder/ChannelFinderService/wiki).

### Configuration

By default, the channelfinder service will start on port 8080 with the default settings. To start with a
different `application.properties` file:

```bash
java -Dspring.config.location=file:./application.properties -jar ChannelFinder-*.jar
```

The default authentication is `demo_auth`, with users, passwords and roles set by the `demo_auth.*` properties in
[`application.properties`](src/main/resources/application.properties).
An embedded LDAP server with users and roles defined in the [`cf.ldif`](src/main/resources/cf.ldif) file can be
enabled with `embedded_ldap.enabled=true`.
Note that both contain **default credentials** and should only be used during testing and evaluation.

### Verification

To check that the server is running correctly, visit [the default homepage](http://localhost:8080/). For more
information on the api see the [swagger docs endpoint](http://localhost:8080/swagger-ui/index.html). 

## Development

It's strongly encouraged to use a modern IDE such as [IntelliJ IDEA](https://www.jetbrains.com/idea/)
or [Eclipse](https://eclipseide.org/).

* Prerequisites

    * JDK 25
    * Maven (via package manager or via the wrapper `./mvnw`) (version specified
      in [the wrapper properties](./.mvn/wrapper/maven-wrapper.properties))

The commands below use the Maven wrapper `./mvnw`. An installed `mvn` works as well.

To build:

```bash
./mvnw clean install
```

To test:

```bash
./mvnw test
```

To run the server in development (you need a running version of Elasticsearch)

```bash
./mvnw spring-boot:run
```

### Integration tests

Integration tests (`*IT`) are skipped by default. Those that need Elasticsearch start a single Elasticsearch container
with [Testcontainers](https://testcontainers.com/) on a random port, so only a running Docker engine is required.

```bash
./mvnw test-compile failsafe:integration-test failsafe:verify -DskipITs=false
```

To run them against an Elasticsearch that is already running instead, pass its URL:

```bash
./mvnw test-compile failsafe:integration-test failsafe:verify -DskipITs=false -Delasticsearch.host_urls=http://localhost:9200
```

The Elasticsearch version of the container is the `elasticsearch.server.version` property in `pom.xml`. It defaults to
the version of the Elasticsearch client. To test against another version, override it:

```bash
./mvnw test-compile failsafe:integration-test failsafe:verify -DskipITs=false -Delasticsearch.server.version=8.19.0
```

`compose.yml` sets its own Elasticsearch image and does not follow this property.

### Release ChannelFinder Server binaries to Maven Central

ChannelFinderService follows the Maven prepare/perform/publish process.
Releases retain the `ChannelFinder-<version>` tag format. They include the executable Spring Boot JAR, sources,
Javadoc, and GPG signatures.

#### Setup

- Use JDK 25, Git, and the Maven wrapper, and start from a clean checkout. Configure Git
  authentication to push commits and tags to the POM's SCM developer connection.
- Obtain access to the `org.phoebus` namespace in the [Central Publisher Portal](https://central.sonatype.com/) and
  generate a [user token](https://central.sonatype.org/publish/generate-portal-token/). Add its credentials to your
  local Maven `settings.xml`; do not commit them:

```xml
<servers>
    <server>
        <id>phoebus-releases</id>
        <username>USER_TOKEN_USERNAME</username>
        <password>USER_TOKEN_PASSWORD</password>
    </server>
</servers>
```

- Configure GPG with a signing key whose public key is published as required by
  [Central's requirements](https://central.sonatype.org/publish/requirements/#sign-files-with-gpgpgp).

#### Prepare the release

```bash
./mvnw release:prepare
```  

Choose the release version, tag, and next development snapshot version when prompted. The plugin checks the working
tree, builds the release, commits the release version, pushes its tag, and commits the next snapshot version. See the
[Maven release preparation documentation](https://maven.apache.org/maven-release/maven-release-plugin/usage/prepare-release.html).

Pushing the tag independently starts the existing GHCR image workflow. The image can therefore be published even if
the subsequent Maven Central deployment or manual publication fails.

#### Perform the release

```bash
./mvnw release:perform
```

This checks out the prepared tag, activates the `docs` and `releases` profiles, builds and signs the artifacts, and
uploads a deployment to the Central Publisher Portal for validation. It does not publish the deployment automatically.

#### Publish

Review the validated deployment at [Central Publisher Portal deployments](https://central.sonatype.com/publishing/deployments)
and select **Publish**. Publishing a release is irreversible.

If preparation fails, inspect the output, Git state, and any remote tag before resuming or using
[`release:rollback`](https://maven.apache.org/maven-release/maven-release-plugin/usage/rollback-release.html).
If deployment fails, inspect the Portal deployment and the existing tag before retrying `release:perform`. Do not
recreate or move a published release tag or reuse an already published version; also check the GHCR workflow separately.
