package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.property.PropertyType;
import com.trackit.investmentservice.property.PropertyValue;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class PropertyResponseDTO {

    private String id;
    @Schema(implementation = PropertyType.class)
    private String type;
    private String name;
    @Nullable private PlaceDTO place;
    @Nullable private String area;
    private String sharePct;
    @Nullable private String soldOn;

    //TrackIt keeps valuing it, instead of counting what the user typed last
    private boolean estimated;
    private boolean canBeEstimated;
    //When nearby sales were last looked up, also when there were too few to say anything
    @Nullable private String checkedOn;

    //The user's part of it today, in the main currency. Null once it's sold, and while nothing is known.
    @Nullable private String value;
    //The newest estimate, also of the user's part and in the main currency
    @Nullable private PropertyEstimateResponseDTO estimate;
    //Of the whole of it, in zł, the newest first
    private List<PropertyValueResponseDTO> values;

    @Getter
    @Setter
    public static class PropertyEstimateResponseDTO {
        private String date;
        @Nullable private String value;
        //About 7 in 10 flats like it are sold between them
        @Nullable private String low;
        @Nullable private String high;
        private int sales;
        //The furthest of them, in metres
        private int distance;
        private String newestSale;
    }

    @Getter
    @Setter
    public static class PropertyValueResponseDTO {
        private String date;
        private String value;
        @Schema(implementation = PropertyValue.Source.class)
        private String source;
    }
}
