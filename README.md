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

#### Upgrading an existing Elasticsearch 8 deployment

Do not start the Elasticsearch 9.5.7 image directly on an 8.18.x data volume. Keep the existing
`channelfinder-es-data` volume and follow [Elastic's major upgrade instructions](https://www.elastic.co/docs/deploy-manage/upgrade/prepare-to-upgrade):

1. Stop ChannelFinder and take a verified Elasticsearch snapshot before changing the image.
2. Start only Elasticsearch on the latest 8.19.x patch release with the existing volume. Verify that
   the cluster and ChannelFinder indices are healthy, resolve any upgrade blockers, and take a fresh snapshot.
3. Stop Elasticsearch, restore the image tag from `compose.yml` (9.5.7), and start Elasticsearch on
   the same volume. Verify cluster health and the indices before starting the upgraded ChannelFinder.

Do not use `docker compose down -v` during the upgrade: it removes the data volume. Fresh installations
can use the supplied Compose file as-is. The same 8.19.x upgrade step applies to manual deployments.

### Manual Installation

* Prerequisites

    * JDK 25
    * Elasticsearch 9.5.x (tested with 9.5.7)
    * **For authN/authZ using LDAP:** LDAP server, e.g. OpenLDAP

#### Setup Elasticsearch

Options:

- Download and install Elasticsearch (version 9.5.7)
  from [elastic.com](https://www.elastic.co) following the instructions for
  your platform.
- Install the elastic server from your distribution using a package manager.
- Run Elasticsearch in a [docker container](https://www.elastic.co/guide/en/elasticsearch/reference/current/docker.html)

#### Running

```bash
sudo apt-get install openjdk-25-jre git curl wget
sudo systemctl start elasticsearch # Or other command to run elastic search

# Replace version with the release you want
wget https://github.com/ChannelFinder/ChannelFinderService/releases/download/v{version}/ChannelFinder-{version}.jar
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
./mvnw test-compile failsafe:integration-test failsafe:verify -DskipITs=false -Delasticsearch.server.version=9.5.6
```

`compose.yml` sets its own Elasticsearch image and does not follow this property.

### Release ChannelFinder Server binaries

Push a `v<major>.<minor>.<patch>` tag from the commit you want to release:

```bash
git tag v5.1.2
git push origin v5.1.2
```

The release workflow runs unit tests and strips the leading `v` to set the Maven version. It publishes signed artifacts
to Maven Central (`org.phoebus:ChannelFinder`), then creates a GitHub Release with the runnable
`ChannelFinder-<version>.jar`. Tags with `-alpha`, `-beta`, or `-rc` still publish to Maven Central and are marked as
prereleases on GitHub. Docker image publishing runs independently for the same release tags.

Before pushing a release tag, configure these GitHub Actions secrets:

- `SONATYPE_USERNAME` and `SONATYPE_PASSWORD`: Central Portal user token credentials authorized to publish `org.phoebus`.
- `GPG_PRIVATE_KEY`: Base64-encoded GPG private key for signing. The corresponding public key must be published to a keyserver supported by Maven Central.
- `GPG_PASSPHRASE`: Passphrase for the signing key, if it has one.

Publishing a release is irreversible. If deployment fails, inspect the Portal deployment and existing tag before
retrying; do not recreate or move a published release tag or reuse an already published version.
