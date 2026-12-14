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

    public static RowException failed(String reason) {
        return new RowException(IssueKind.FAILED, reason);
    }
}
