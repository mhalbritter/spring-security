/*
 * Copyright 2004-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.security.convention.versions;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.spring.gradle.TestKit;
import org.gradle.testkit.runner.BuildResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link VerifyDependenciesVersionsPlugin}.
 *
 * @author Moritz Halbritter
 */
class VerifyDependenciesVersionsPluginITest {

	// Differs from the catalog, so the task fails if it reads the POM served below
	private static final String SERVED_JWT_VERSION = "0.0.0-test";

	// e.g. /maven2/com/nimbusds/oauth2-oidc-sdk/11.0/oauth2-oidc-sdk-11.0.pom
	private static final String POM_PATH = "/maven2/com/nimbusds/oauth2-oidc-sdk/";

	private static final int OK = 200;

	private static final int NOT_FOUND = 404;

	// No body
	private static final int EMPTY = -1;

	private HttpServer repository;

	private TestKit testKit;

	@BeforeEach
	void setup(@TempDir Path tempDir) throws IOException {
		this.testKit = new TestKit(tempDir.toFile());
		this.repository = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		this.repository.createContext("/", VerifyDependenciesVersionsPluginITest::servePom);
		this.repository.start();
	}

	@AfterEach
	void cleanup() {
		this.repository.stop(0);
	}

	@Test
	void verifyReadsPomFromProjectRepositories() throws Exception {
		String repositoryUrl = "http://localhost:" + this.repository.getAddress().getPort() + "/maven2/";

		BuildResult result = this.testKit.withProjectResource("samples/versions/verify/")
			.withArguments("verifyDependenciesVersions", "-PrepositoryUrl=" + repositoryUrl)
			.buildAndFail();

		assertThat(result.getOutput()).contains("Found transitive nimbus-jose-jwt:" + SERVED_JWT_VERSION);
	}

	// Serves oauth2-oidc-sdk POMs depending on nimbus-jose-jwt SERVED_JWT_VERSION, 404 for anything else
	private static void servePom(HttpExchange exchange) throws IOException {
		String path = exchange.getRequestURI().getPath();
		if (!path.startsWith(POM_PATH) || !path.endsWith(".pom")) {
			exchange.sendResponseHeaders(NOT_FOUND, EMPTY);
			exchange.close();
			return;
		}

		// e.g. 11.0/oauth2-oidc-sdk-11.0.pom -> 11.0
		String version = path.substring(POM_PATH.length(), path.indexOf('/', POM_PATH.length()));
		byte[] body = pom(version).getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(OK, body.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(body);
		}
	}

	private static String pom(String version) {
		return """
				<project>
					<modelVersion>4.0.0</modelVersion>
					<groupId>com.nimbusds</groupId>
					<artifactId>oauth2-oidc-sdk</artifactId>
					<version>%s</version>
					<dependencies>
						<dependency>
							<groupId>com.nimbusds</groupId>
							<artifactId>nimbus-jose-jwt</artifactId>
							<version>%s</version>
						</dependency>
					</dependencies>
				</project>
				""".formatted(version, SERVED_JWT_VERSION);
	}

}
