package com.rookies6.DoQFlowAI.lab;

import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;

@Configuration
@Profile("lab & !prod & !production")
public class LabServerConfig {

	@Bean
	WebServerFactoryCustomizer<TomcatServletWebServerFactory> labTomcatCustomizer(VulnToggle vulnToggle) {
		return factory -> {
			// === [VULN 7-1] guideline:7-1 | owner:P4 | START ===
			if (vulnToggle.on("7-1")) {
				factory.addConnectorCustomizers(connector -> connector.setAllowTrace(true));
			}
			// === [VULN 7-1] END ===
		};
	}

	@Bean
	HttpFirewall labHttpFirewall(VulnToggle vulnToggle) {
		StrictHttpFirewall firewall = new StrictHttpFirewall();
		// === [VULN 7-1] guideline:7-1 | owner:P4 | START ===
		if (vulnToggle.on("7-1")) {
			firewall.setUnsafeAllowAnyHttpMethod(true);
		}
		// === [VULN 7-1] END ===
		return firewall;
	}
}