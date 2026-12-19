package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.IssueKind;
import lombok.Getter;

//One row can't be imported, the rest of the file still can
//The reason is stored and shown to the user, so never put amounts or names in it
@Getter
public class RowException extends RuntimeException {

    private final IssueKind kind;

    private RowException(IssueKind kind, String reason) {
        super(reason);
        this.kind = kind;
    }

    public static RowException skipped(String reason) {
        return new RowException(IssueKind.SKIPPED, reason);
    }

    //A kind of row the parser doesn't know. The type is the broker's name for the kind, never the row's contents.
    public static RowException unknown(String type) {
        return new RowException(IssueKind.UNKNOWN, "'" + type + "' is a kind of row TrackIt doesn't know");
    }

    //For files whose name of the kind can't be shown, because it is mixed with the row's contents
    public static RowException unknown() {
        return new RowException(IssueKind.UNKNOWN, "This is a kind of row TrackIt doesn't know");
    }

    public static RowException failed(String reason) {
        return new RowException(IssueKind.FAILED, reason);
    }
}
