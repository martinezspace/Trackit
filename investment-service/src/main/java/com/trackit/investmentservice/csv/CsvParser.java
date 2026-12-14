package com.trackit.investmentservice.csv;

import java.io.InputStream;

//One implementation per broker format - also covers Excel files
public interface CsvParser {

    //Throws FileFormatException when the file as a whole can't be used
    ParsedFile parse(InputStream fileStream);
}
