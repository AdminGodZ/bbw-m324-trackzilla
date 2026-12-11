package ch.bbw.bugtracker;

import ch.clip.trackzilla.common.PersonDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class ApplicationOwnerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void ownerFelderKommenAusPersonDto() {
        Application app = new Application("Bug Tracker", 1, "An app to track defects.", "john Doe", "Business - Owner");

        assertThat(app.getOwner()).isEqualTo(new PersonDto(1, "john", "Doe", "Business - Owner"));
        assertThat(app.getOwnerName()).isEqualTo("john Doe");
        assertThat(app.getOwnerRole()).isEqualTo("Business - Owner");
    }

    @Test
    void restAntwortHatDieselbenFelderWieVorher() throws Exception {
        mockMvc.perform(get("/applications/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bug Tracker"))
                .andExpect(jsonPath("$.ownerId").value(1))
                .andExpect(jsonPath("$.ownerName").hasJsonPath())
                .andExpect(jsonPath("$.ownerRole").hasJsonPath())
                .andExpect(jsonPath("$.owner").doesNotExist());
    }
}
