package com.rookies6.DoQFlowAI.lab;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@Profile("lab & !prod & !production")
public class LabServerConfig {

	@Bean
	WebServerFactoryCustomizer<TomcatServletWebServerFactory> labTomcatCustomizer(VulnToggle vulnToggle) {
		return factory -> {
			// === [VULN 7-1] guideline:7-1 | owner:P4 | START ===
			if (vulnToggle.on("7-1")) {   // 🔴 INSECURE
				factory.addConnectorCustomizers(connector -> connector.setAllowTrace(true));
			}
			// === [VULN 7-1] END ===
			// === [VULN 7-3] guideline:7-3 | owner:P4 | START ===
			if (vulnToggle.on("7-3")) {   // 🔴 INSECURE
				factory.addConnectorCustomizers(connector -> connector.setProperty("server", "Apache-Tomcat/11.0 (FAKE-LAB)"));
			}
			// === [VULN 7-3] END ===
		};
	}

	// HttpFirewall 빈은 컨텍스트에 하나일 때만 적용된다. 방화벽 완화가 필요한 항목은 이 빈 안에 토글로 추가한다.
	@Bean
	HttpFirewall labHttpFirewall(VulnToggle vulnToggle) {
		StrictHttpFirewall firewall = new StrictHttpFirewall();
		// === [VULN 7-1] guideline:7-1 | owner:P4 | START ===
		if (vulnToggle.on("7-1")) {   // 🔴 INSECURE
			firewall.setUnsafeAllowAnyHttpMethod(true);
		}
		// === [VULN 7-1] END ===
		return firewall;
	}

	@Bean
	LabPoweredByFilter labPoweredByFilter(VulnToggle vulnToggle) {
		return new LabPoweredByFilter(vulnToggle);
	}

	static class LabPoweredByFilter extends OncePerRequestFilter implements Ordered {

		private final VulnToggle vulnToggle;

		LabPoweredByFilter(VulnToggle vulnToggle) {
			this.vulnToggle = vulnToggle;
		}

		@Override
		protected void doFilterInternal(HttpServletRequest request,
				HttpServletResponse response,
				FilterChain filterChain) throws ServletException, IOException {
			// === [VULN 7-3] guideline:7-3 | owner:P4 | START ===
			if (vulnToggle.on("7-3")) {   // 🔴 INSECURE
				response.setHeader("X-Powered-By", "Spring Boot 4.0 (FAKE-LAB)");
			}
			// === [VULN 7-3] END ===
			filterChain.doFilter(request, response);
		}

		@Override
		public int getOrder() {
			return Ordered.HIGHEST_PRECEDENCE + 1;
		}
	}
}
