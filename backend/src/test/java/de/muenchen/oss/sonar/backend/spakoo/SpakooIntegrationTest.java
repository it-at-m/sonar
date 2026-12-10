package de.muenchen.oss.sonar.backend.spakoo;

import static de.muenchen.oss.sonar.backend.TestConstants.SPRING_TEST_PROFILE;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.muenchen.oss.sonar.backend.TestSecurityConfiguration;
import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungRepository;
import de.muenchen.oss.sonar.backend.berechnung.BerechnungRepository;
import de.muenchen.oss.sonar.backend.projekt.ProjektRepository;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdresseDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdressenperiodeDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAntwortDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvFlurstueckDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvNutzungsartDto;
import de.muenchen.oss.sonar.backend.spakoo.client.SpakooClient;
import de.muenchen.oss.sonar.backend.theentity.TheEntityRepository;
import de.muenchen.oss.sonar.backend.widerspruch.WiderspruchRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.autoconfigure.exclude="
                        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                        + "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration,"
                        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
                        + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration,"
                        + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration" }
)
@AutoConfigureMockMvc
@ActiveProfiles(profiles = { SPRING_TEST_PROFILE })
@Import(TestSecurityConfiguration.class)
class SpakooIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SpakooClient spakooClient;

    @MockitoBean
    private AbrechnungRepository abrechnungRepository;

    @MockitoBean
    private BerechnungRepository berechnungRepository;

    @MockitoBean
    private ProjektRepository projektRepository;

    @MockitoBean
    private TheEntityRepository theEntityRepository;

    @MockitoBean
    private WiderspruchRepository widerspruchRepository;

    @Nested
    class GetProjektVorlage {
        @Test
        void givenKnownProjektnummer_thenReturnTheVorlage() throws Exception {
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.of(new KookvAntwortDto()
                    .datumBeginnVe("20260330")
                    .datumEndeVe("20260902")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06", "11")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("MARIENPLATZ").hnrVon("0008").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("001")))));

            mockMvc.perform(get("/spakoo/projekt/{projektnummer}", "2507318MMB0300")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projektnummer").value("2507318MMB0300"))
                    .andExpect(jsonPath("$.stadtbezirk").value("BEZIRK_01_ALTSTADT_LEHEL"))
                    .andExpect(jsonPath("$.abrechnungBeginn").value("2026-03-30"))
                    .andExpect(jsonPath("$.abrechnungEnde").value("2026-09-02"))
                    .andExpect(jsonPath("$.adressen[0].art").value("ADRESSE"))
                    .andExpect(jsonPath("$.adressen[0].adresse").value("MARIENPLATZ"))
                    .andExpect(jsonPath("$.adressen[0].hausnummerVon").value("8"))
                    .andExpect(jsonPath("$.adressen[0].nutzungen[0]").value("BAUZAUN"))
                    .andExpect(jsonPath("$.adressen[0].nutzungen[1]").value("MATERIALLAGERUNG"));
        }

        @Test
        void givenStadtbezirkOutsideThoseOfTheUser_thenReturnForbidden() throws Exception {
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.of(new KookvAntwortDto()
                    .datumBeginnVe("20260330")
                    .datumEndeVe("20260902")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06", "11")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("MARIENPLATZ").hnrVon("0008").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("001")))));

            mockMvc.perform(get("/spakoo/projekt/{projektnummer}", "2507318MMB0300")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void givenUnknownProjektnummer_thenReturnNotFound() throws Exception {
            when(spakooClient.findKookv("0000000XXX0000")).thenReturn(Optional.empty());

            mockMvc.perform(get("/spakoo/projekt/{projektnummer}", "0000000XXX0000")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte"))
                    .andExpect(status().isNotFound());
        }

        @Test
        void givenUnreachableSpakoo_thenReturnBadGateway() throws Exception {
            when(spakooClient.findKookv("2507318MMB0300"))
                    .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, SpakooClient.MSG_NOT_REACHABLE));

            mockMvc.perform(get("/spakoo/projekt/{projektnummer}", "2507318MMB0300")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte"))
                    .andExpect(status().isBadGateway());
        }

        @Test
        void givenTooShortProjektnummer_thenReturnBadRequest() throws Exception {
            mockMvc.perform(get("/spakoo/projekt/{projektnummer}", "2507318MMB030")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void givenTooLongProjektnummer_thenReturnBadRequest() throws Exception {
            mockMvc.perform(get("/spakoo/projekt/{projektnummer}", "2507318MMB03000")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void givenNoToken_thenReturnUnauthorized() throws Exception {
            mockMvc.perform(get("/spakoo/projekt/{projektnummer}", "2507318MMB0300"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
