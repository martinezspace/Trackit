package com.trackit.investmentservice.csv;

import java.util.Locale;
import java.util.Map;

/**
 * The Warsaw exchange's short names, such as "PKNORLEN", which are all that Polish brokers' files call a share. These
 * are the ones traded most, each checked with OpenFIGI. One that isn't here is still imported, but without market
 * prices when the file has no ISIN either: it's valued at the price of its last trade until it's added.
 */
final class WarsawNames {

    //The ticker is null when price providers may know it by another one, and then the ISIN finds the prices
    record Share(String ticker, String isin) {
    }

    private static final Map<String, Share> SHARES = Map.ofEntries(
            share("11BIT", "11B.PL", "PL11BTS00015"),
            share("ALIOR", "ALR.PL", "PLALIOR00045"),
            share("ALLEGRO", "ALE.PL", "LU2237380790"),
            share("AMBRA", "AMB.PL", "PLAMBRA00013"),
            share("AMREST", "EAT.PL", "ES0105375002"),
            share("APATOR", "APT.PL", "PLAPATR00018"),
            share("ASBIS", "ASB.PL", "CY1000031710"),
            share("ASSECOPOL", "ACP.PL", "PLSOFTB00016"),
            share("ASSECOSEE", "ASE.PL", "PLASSEE00014"),
            share("BENEFIT", "BFT.PL", "PLBNFTS00018"),
            share("BNPPPL", null, "PLBGZ0000010"),
            share("BOGDANKA", "LWB.PL", "PLLWBGD00016"),
            share("BUDIMEX", "BDX.PL", "PLBUDMX00013"),
            share("CCC", "MDV.PL", "PLCCC0000016"),
            share("CDPROJEKT", "CDR.PL", "PLOPTTC00011"),
            share("COGNOR", "COG.PL", "PLCNTSL00014"),
            share("CREEPYJAR", "CRJ.PL", "PLCRPJR00019"),
            share("CYFRPLSAT", "CPS.PL", "PLCFRPT00013"),
            share("DEVELIA", "DVL.PL", "PLLCCRP00017"),
            share("DIAG", "DIA.PL", "PLDGNST00012"),
            share("DINOPL", "DNP.PL", "PLDINPL00011"),
            share("DOMDEV", "DOM.PL", "PLDMDVL00012"),
            share("ENEA", "ENA.PL", "PLENEA000013"),
            share("ETFDAX", null, "LU0252633754"),
            share("ETFSP500", null, "LU0496786574"),
            share("EUROCASH", "EUR.PL", "PLEURCH00011"),
            share("GPW", "GPW.PL", "PLGPW0000017"),
            share("GRUPAAZOTY", "ATT.PL", "PLZATRM00012"),
            share("HANDLOWY", "BHW.PL", "PLBH00000012"),
            share("HUUUGE", "HUG.PL", "US44853H1086"),
            share("INGBSK", "ING.PL", "PLBSK0000017"),
            share("INTERCARS", "CAR.PL", "PLINTCS00010"),
            share("JSW", "JSW.PL", "PLJSW0000015"),
            share("KERNEL", "KER.PL", "LU0327357389"),
            share("KETY", "KTY.PL", "PLKETY000011"),
            share("KGHM", "KGH.PL", "PLKGHM000017"),
            share("KOGENERA", "KGN.PL", "PLKGNRC00015"),
            share("KRUK", "KRU.PL", "PLKRK0000010"),
            share("LPP", "LPP.PL", "PLLPP0000011"),
            share("LUBAWA", "LBW.PL", "PLLUBAW00013"),
            share("MBANK", "MBK.PL", "PLBRE0000012"),
            share("MERCATOR", "MRC.PL", "PLMRCTR00015"),
            share("MILLENNIUM", "MIL.PL", "PLBIG0000016"),
            share("MOBRUK", "MBR.PL", "PLMOBRK00013"),
            share("MODIVO", "MDV.PL", "PLCCC0000016"),
            share("NEUCA", "NEU.PL", "PLTRFRM00018"),
            share("ORANGEPL", "OPL.PL", "PLTLKPL00017"),
            share("PEKAO", "PEO.PL", "PLPEKAO00016"),
            share("PEPCO", "PCO.PL", "NL0015000AU7"),
            share("PGE", "PGE.PL", "PLPGER000010"),
            share("PKNORLEN", "PKN.PL", "PLPKN0000018"),
            share("PKOBP", "PKO.PL", "PLPKO0000016"),
            share("PLAYWAY", "PLW.PL", "PLPLAYW00015"),
            share("PZU", "PZU.PL", "PLPZU0000011"),
            share("RAINBOW", "RBW.PL", "PLRNBWT00031"),
            share("RYVU", "RVU.PL", "PLSELVT00013"),
            share("SANPL", "EBP.PL", "PLBZ00000044"),
            share("SELVITA", "SLV.PL", "PLSLVCR00029"),
            share("STALPROD", "STP.PL", "PLSTLPD00017"),
            share("SYNEKTIK", "SNT.PL", "PLSNKTK00019"),
            share("TAURONPE", "TPE.PL", "PLTAURN00011"),
            share("TEXT", "TXT.PL", "PLLVTSF00010"),
            share("TSGAMES", "TEN.PL", "PLTSQGM00016"),
            share("VOXEL", "VOX.PL", "PLVOXEL00014"),
            share("WIRTUALNA", "WPL.PL", "PLWRTPL00027"),
            share("XTB", "XTB.PL", "PLXTRDM00011"),
            share("ZABKA", "ZAB.PL", "LU2910446546"));

    private WarsawNames() {
    }

    //Null when it isn't known. Brokers add the market or the kind to some names: "SIMFABRIC-NC", "HUUUGE-C".
    static Share of(String name) {
        String plain = name.toUpperCase(Locale.ROOT).replace(" ", "");
        int market = plain.indexOf('-');
        return SHARES.get(market > 0 ? plain.substring(0, market) : plain);
    }

    //The exchange's name for a row with only an ISIN. Null when it isn't known.
    static String nameOf(String isin) {
        return SHARES.entrySet().stream().filter(each -> each.getValue().isin().equals(isin)).map(Map.Entry::getKey)
                .sorted().findFirst().orElse(null);
    }

    private static Map.Entry<String, Share> share(String name, String ticker, String isin) {
        return Map.entry(name, new Share(ticker, isin));
    }
}
