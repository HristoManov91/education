>>SOURCE FORMAT FREE
identification division.
program-id. MAINBATCH.
data division.
working-storage section.
01 ws-amount pic 9(4).
01 ws-decision pic x(6).
procedure division.
    accept ws-amount
    call "CLAIMRULE" using ws-amount ws-decision
    display ws-decision
    stop run.
