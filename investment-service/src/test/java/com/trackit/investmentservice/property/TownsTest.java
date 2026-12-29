package com.trackit.investmentservice.property;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

//With the real list of towns
class TownsTest {

    private final Towns towns = new Towns();

    @Test
    void find_putsTheCityFirst_beforeVillagesWithItsName() {
        assertThat(towns.find("Gdyn")).first().isEqualTo(new Town("0934100", "Gdynia", "Gdynia", "Gdynia", "pomorskie"));
        assertThat(towns.find("warszawa")).first().extracting(Town::id).isEqualTo("0918123");
        assertThat(towns.find("Gdynia")).extracting(Town::where)
                .containsExactly("pomorskie", "Brodnica, kujawsko-pomorskie", "Kurzętnik, warmińsko-mazurskie", "Lubiewo, kujawsko-pomorskie");
    }

    @Test
    void find_doesntNeedPolishLettersOrHyphens() {
        assertThat(towns.find("lodz")).first().extracting(Town::name).isEqualTo("Łódź");
        assertThat(towns.find("bielsko biala")).first().extracting(Town::name).isEqualTo("Bielsko-Biała");
    }

    @Test
    void find_looksAtLaterWordsToo() {
        assertThat(towns.find("Wola Zduńska")).extracting(Town::name).contains("Zduńska Wola");
    }

    @Test
    void find_isShort_andEmptyForNothing() {
        assertThat(towns.find("a")).hasSize(8);
        assertThat(towns.find("  ")).isEmpty();
        assertThat(towns.find("Nibylandia")).isEmpty();
    }
}
