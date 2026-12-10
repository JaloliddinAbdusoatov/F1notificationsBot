package testTgbot.F1notification.openf1;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import testTgbot.F1notification.openf1.dto.SessionResultDto;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenF1ClientTests {

    @Test
    void cachesSuccessfulResultsButRetriesFailuresAndUnpublishedResults() {
        String baseUrl = "https://openf1.example.test/v1";
        String url = baseUrl + "/session_result?session_key=84";
        RestClient.Builder builder = RestClient.builder().baseUrl(baseUrl);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(url)).andRespond(withServerError());
        server.expect(requestTo(url)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        server.expect(requestTo(url)).andRespond(withSuccess(
                "[{\"driver_number\":44,\"position\":1}]", MediaType.APPLICATION_JSON));

        var settings = new OpenF1Properties.CacheSettings(Duration.ofMinutes(1), Duration.ofMinutes(5),
                Duration.ofMinutes(30));
        OpenF1Client client = new OpenF1Client(builder.build(), new OpenF1Properties(baseUrl, settings));

        assertThat(client.getSessionResults(84L)).isEmpty();
        assertThat(client.getSessionResults(84L)).isEmpty();
        assertThat(client.getSessionResults(84L)).extracting(SessionResultDto::driverNumber).containsExactly(44);
        assertThat(client.getSessionResults(84L)).extracting(SessionResultDto::driverNumber).containsExactly(44);
        server.verify();
    }
}
