package org.ihtsdo.otf.transformationandtemplate.service.client;

import com.sun.net.httpserver.HttpServer;
import org.ihtsdo.otf.transformationandtemplate.domain.Concept;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnowstormClientTest {

	private static final String BRANCH = "MAIN";

	private HttpServer snowstorm;
	private final List<String> receivedQueries = new CopyOnWriteArrayList<>();
	private SnowstormClient snowstormClient;

	@BeforeEach
	void setUp() throws IOException {
		snowstorm = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		snowstorm.createContext("/", exchange -> {
			receivedQueries.add(exchange.getRequestURI().getQuery());
			byte[] body = "{\"items\":[]}".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, body.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		});
		snowstorm.start();
		String snowstormUrl = "http://localhost:" + snowstorm.getAddress().getPort();
		snowstormClient = SnowstormClient.createClientForUser(snowstormUrl, null, null);
	}

	@AfterEach
	void tearDown() {
		snowstorm.stop(0);
	}

	@Test
	void getConcepts_ShouldNotCallSnowstorm_WhenNoIdsGiven() {
		List<Concept> concepts = snowstormClient.getConcepts(BRANCH, Collections.emptyList());

		assertTrue(concepts.isEmpty());
		assertEquals(Collections.emptyList(), receivedQueries, "Snowstorm rejects limit=0, so no request should be sent");
	}

	@Test
	void getConcepts_ShouldRequestEachIdOnce_WhenIdsRepeated() {
		snowstormClient.getConcepts(BRANCH, List.of("1", "1", "2"));

		assertEquals(1, receivedQueries.size());
		List<String> params = Arrays.asList(receivedQueries.get(0).split("&"));
		assertEquals(List.of("conceptIds=1", "conceptIds=2"), params.stream().filter(p -> p.startsWith("conceptIds=")).toList());
		assertTrue(params.contains("limit=2"), "Expected limit=2 in " + params);
	}
}
