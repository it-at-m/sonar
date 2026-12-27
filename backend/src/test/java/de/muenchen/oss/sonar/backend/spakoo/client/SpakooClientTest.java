package de.muenchen.oss.sonar.backend.spakoo.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdresseDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdressenperiodeDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAntwortDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvControllerApi;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvFlurstueckDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvKundenDateienDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvNutzungsartDto;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

class SpakooClientTest {

    private MockRestServiceServer spakoo;

    private SpakooClient unitUnderTest;

    @BeforeEach
    void setUp() {
        final RestClient.Builder restClientBuilder = RestClient.builder().baseUrl("http://spakoo.test");
        spakoo = MockRestServiceServer.bindTo(restClientBuilder).build();
        final KookvControllerApi kookvApi = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClientBuilder.build())).build()
                .createClient(KookvControllerApi.class);
        unitUnderTest = new SpakooClient(kookvApi);
    }

    @Nested
    class FindKookv {
        @Test
        void givenKnownProjektnummer_thenReturnTheResponse() {
            spakoo.expect(requestTo("http://spakoo.test/api/kookv/projects/2508427MMB0300"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                            {
                              "quitt": "000",
                              "projnr_bs": "2508427MMB0300",
                              "kunden_dateien": { "name1": "Kieselwerk Bau GmbH" },
                              "nutzungsart": { "code": ["08", "07", ""], "sonstiges_text": "" },
                              "datum_beginn_ve": "20251216",
                              "datum_ende_ve": "20261215",
                              "adressenperiode": [
                                {
                                  "adresse": { "strassenklartext": "BIRKENWINKEL", "str_nr": "99003", "hnr_von": "0043", "bu_von": "", "hnr_bis": "0045" },
                                  "flurstueck": { "flurnr": "" },
                                  "lage": "",
                                  "stadtbezirk": "009",
                                  "laenge": "3.20",
                                  "breite": "0.55",
                                  "flaeche": "",
                                  "anzahl_masten": "0"
                                }
                              ]
                            }
                            """, MediaType.APPLICATION_JSON));

            assertThat(unitUnderTest.findKookv("2508427MMB0300")).contains(new KookvAntwortDto()
                    .quitt("000")
                    .projnrBs("2508427MMB0300")
                    .kundenDateien(new KookvKundenDateienDto().name1("Kieselwerk Bau GmbH"))
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("08", "07", "")).sonstigesText(""))
                    .datumBeginnVe("20251216")
                    .datumEndeVe("20261215")
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("BIRKENWINKEL").strNr("99003").hnrVon("0043").buVon("").hnrBis("0045"))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .lage("")
                                    .stadtbezirk("009")
                                    .laenge("3.20")
                                    .breite("0.55")
                                    .flaeche("")
                                    .anzahlMasten("0"))));
        }

        @Test
        void givenFieldOutsideTheSpec_thenIgnoreIt() {
            spakoo.expect(requestTo("http://spakoo.test/api/kookv/projects/2508427MMB0300"))
                    .andRespond(withSuccess("""
                            {
                              "datum_beginn_ve": "20251216",
                              "sachbearbeitung": { "name": "Huber" }
                            }
                            """, MediaType.APPLICATION_JSON));

            assertThat(unitUnderTest.findKookv("2508427MMB0300")).contains(new KookvAntwortDto().datumBeginnVe("20251216"));
        }

        @Test
        void givenUnknownProjektnummer_thenReturnEmpty() {
            spakoo.expect(requestTo("http://spakoo.test/api/kookv/projects/0000000XXX0000"))
                    .andRespond(withResourceNotFound());

            assertThat(unitUnderTest.findKookv("0000000XXX0000")).isEmpty();
        }

        @Test
        void givenServerError_thenThrowBadGateway() {
            spakoo.expect(requestTo("http://spakoo.test/api/kookv/projects/2508427MMB0300"))
                    .andRespond(withServerError());

            assertThatThrownBy(() -> unitUnderTest.findKookv("2508427MMB0300"))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
        }
    }
}
