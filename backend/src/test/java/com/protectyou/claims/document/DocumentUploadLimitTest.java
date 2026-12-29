package com.protectyou.claims.document;

import static org.assertj.core.api.Assertions.assertThat;

import com.protectyou.claims.support.TestData;
import com.protectyou.claims.support.TestData.TestAdjuster;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * The size limit is enforced by the servlet container, which MockMvc skips, so this runs a real
 * server and signs in the way the browser does.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:upload;DB_CLOSE_DELAY=-1",
        "app.documents-dir=target/test-documents",
        "app.outbox.delay-ms=3600000"
})
@Import(TestData.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DocumentUploadLimitTest {

    private static final int LIMIT = 10 * 1024 * 1024;
    private static final String BOUNDARY = "claims-upload-boundary";

    private final CookieManager cookies = new CookieManager();
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

    @LocalServerPort
    private int port;
    @Autowired
    private TestData data;

    private TestAdjuster adjuster;
    private long claimId;

    @BeforeAll
    void createAdjusterAndClaim() {
        adjuster = data.adjuster();
        claimId = data.claim(data.policy("SG", "Claimant"), adjuster.id(), "NEW", "SGD", "0");
    }

    @BeforeEach
    void signIn() throws Exception {
        cookies.getCookieStore().removeAll();   // each test signs in afresh
        send(request("/api/v1/auth/me").GET());   // hands out the CSRF cookie
        var login = send(request("/api/v1/auth/login")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("X-XSRF-TOKEN", csrfToken())
                .POST(BodyPublishers.ofString(
                        "username=" + adjuster.username() + "&password=" + adjuster.password())));
        assertThat(login.statusCode()).isEqualTo(204);
        send(request("/api/v1/auth/me").GET());   // the token changes at sign-in
    }

    @Test
    void fileOfExactlyTenMegabytesIsAccepted() throws Exception {
        var response = upload(LIMIT);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.body()).contains("\"sizeBytes\":" + LIMIT);
    }

    @Test
    void fileOneByteOverTenMegabytesIsRefused() throws Exception {
        var response = upload(LIMIT + 1);

        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(response.body()).contains("\"code\":\"FILE_TOO_LARGE\"");
    }

    private HttpResponse<String> upload(int size) throws Exception {
        byte[] file = new byte[size];
        byte[] magic = "%PDF".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(magic, 0, file, 0, magic.length);

        var body = new ByteArrayOutputStream();
        body.write(ascii("--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"large.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n"));
        body.write(file);
        body.write(ascii("\r\n--" + BOUNDARY + "--\r\n"));

        return send(request("/api/v1/claims/" + claimId + "/documents")
                .header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
                .header("X-XSRF-TOKEN", csrfToken())
                .POST(BodyPublishers.ofByteArray(body.toByteArray())));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return http.send(request.build(), BodyHandlers.ofString());
    }

    private String csrfToken() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("XSRF-TOKEN"))
                .findFirst().orElseThrow().getValue();
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }
}
