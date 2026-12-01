package bg.hristomanov.education.querycontracts;

/** Closed read contract, not an entity or a write command. */
public record EntryRow(Long id,String title) {}
