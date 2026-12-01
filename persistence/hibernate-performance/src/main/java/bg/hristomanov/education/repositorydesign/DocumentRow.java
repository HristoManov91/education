package bg.hristomanov.education.repositorydesign;

/** Read-only projection, not a managed entity or a write command. */
public record DocumentRow(Long id,String title) {}
