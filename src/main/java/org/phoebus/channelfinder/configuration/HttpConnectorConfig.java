package org.phoebus.channelfinder.configuration;

import org.apache.catalina.connector.Connector;
import org.apache.tomcat.util.buf.EncodedSolidusHandling;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.tomcat.CompressionConnectorCustomizer;
import org.springframework.boot.tomcat.TomcatConnectorCustomizer;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.Compression;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HttpConnectorConfig {

  @Value("${server.http.port:8080}")
  private int port;

  @Bean
  @ConditionalOnProperty(name = "server.http.enable")
  public WebServerFactoryCustomizer<TomcatServletWebServerFactory> httpConnectorCustomizer() {
    return factory -> factory.addAdditionalConnectors(getHttpConnector(factory.getCompression()));
  }

  @Bean
  public TomcatConnectorCustomizer encodedSlashesCustomizer() {
    return HttpConnectorConfig::allowEncodedSlashes;
  }

  private Connector getHttpConnector(Compression compression) {
    Connector connector = new Connector("org.apache.coyote.http11.Http11NioProtocol");
    connector.setScheme("http");
    connector.setPort(port);
    allowEncodedSlashes(connector);
    // Spring Boot only applies `server.compression.*` to the main connector
    new CompressionConnectorCustomizer(compression).customize(connector);
    return connector;
  }

  // Names in the path can contain '/' and '\', sent as %2F and %5C
  private static void allowEncodedSlashes(Connector connector) {
    connector.setEncodedSolidusHandling(EncodedSolidusHandling.PASS_THROUGH.getValue());
    connector.setEncodedReverseSolidusHandling(EncodedSolidusHandling.PASS_THROUGH.getValue());
  }
}
