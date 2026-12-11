package pt.upt.studymatch.imports.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ImportResult(int created, List<InitialPassword> initialPasswords) {
    public ImportResult(int created) { this(created, List.of()); }
    public record InitialPassword(String number, String email, String initialPassword) {}
}
