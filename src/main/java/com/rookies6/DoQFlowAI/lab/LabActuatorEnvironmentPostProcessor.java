package com.rookies6.DoQFlowAI.lab;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

public class LabActuatorEnvironmentPostProcessor implements EnvironmentPostProcessor {

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		VulnToggle vulnToggle = new VulnToggle(environment);
		// === [VULN 7-4] guideline:7-4 | owner:P4 | START ===
		if (vulnToggle.on("7-4")) {   // 🔴 INSECURE
			environment.getPropertySources().addFirst(new MapPropertySource("lab-vuln-7-4", Map.of(
					"management.endpoints.web.exposure.include", "*",
					"management.endpoint.env.show-values", "ALWAYS",
					"management.endpoint.heapdump.access", "unrestricted")));
		}
		// === [VULN 7-4] END ===
	}
}
