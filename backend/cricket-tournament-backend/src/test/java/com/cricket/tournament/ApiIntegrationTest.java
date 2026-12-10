package com.cricket.tournament;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired
    private MockMvc mvc;

    // ---------- helpers ----------
    private String adminToken;

    private String adminAuth() throws Exception {
        if (adminToken == null) {
            adminToken = loginToken("testadmin", "testadmin-pass");
        }
        return "Bearer " + adminToken;
    }

    private String loginToken(String user, String pass) throws Exception {
        String res = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"" + pass + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.token");
    }

    // ---------- authentication / authorization ----------

    @Test
    void authRolesAreEnforced() throws Exception {
        // public read + health
        mvc.perform(get("/api/health")).andExpect(status().isOk());
        mvc.perform(get("/api/tournaments/999999")).andExpect(status().isNotFound());

        // anonymous writes rejected
        mvc.perform(post("/api/tournaments").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/health").header("Authorization", "Bearer garbage"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/tournaments").header("Authorization", "Bearer garbage")
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        // register creates a SCORER; duplicates and bad input rejected
        String user = "scorer" + SEQ.incrementAndGet();
        String body = "{\"username\":\"" + user + "\",\"password\":\"password123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("SCORER"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"ab\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());

        // scorer cannot manage tournaments but can reach scoring endpoints
        String scorer = "Bearer " + loginToken(user, "password123");
        mvc.perform(post("/api/tournaments").header("Authorization", scorer)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/innings/999999/deliveries").header("Authorization", scorer)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().is(org.hamcrest.Matchers.not(403)));
    }


    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b,
            String body) throws Exception {
        if (body != null) {
            b = b.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(b.header("Authorization", adminAuth()));
    }

    private long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(
                r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long createTournament(String format) throws Exception {
        String body = """
                {"name":"Cup %d","location":"Pune","format":"%s",
                 "startDate":"%s","endDate":"%s"}""".formatted(
                SEQ.incrementAndGet(), format,
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(10));
        return id(send(post("/api/tournaments"), body).andExpect(status().isCreated()));
    }

    private long createTeam(long tid, String name) throws Exception {
        String body = """
                {"name":"%s","shortName":"tm","homeCity":"City"}""".formatted(name);
        return id(send(post("/api/tournaments/" + tid + "/teams"), body)
                .andExpect(status().isCreated()));
    }

    /** 11 players: 5 bowlers/all-rounders first so bowler selection has choices. */
    private List<Long> createPlayers(long teamId, String prefix) throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= 11; i++) {
            String role = i <= 5 ? (i % 2 == 0 ? "BOWLER" : "ALL_ROUNDER") : "BATTER";
            String body = """
                    {"name":"%s%d","role":"%s","battingStyle":"RIGHT_HAND",
                     "bowlingStyle":"RIGHT_ARM_FAST"}""".formatted(prefix, i, role);
            ids.add(id(send(post("/api/teams/" + teamId + "/players"), body)
                    .andExpect(status().isCreated())));
        }
        return ids;
    }

    private long createMatch(long tid, long t1, long t2, String format, Integer overs)
            throws Exception {
        String body = """
                {"matchName":"M","format":"%s","venue":"Ground",
                 "matchDateTime":"%s","team1Id":%d,"team2Id":%d%s}""".formatted(
                format, java.time.LocalDateTime.now().plusDays(2), t1, t2,
                overs == null ? "" : ",\"scheduledOvers\":" + overs);
        return id(send(post("/api/tournaments/" + tid + "/matches"), body)
                .andExpect(status().isCreated()));
    }

    private long startInnings(long matchId, int no, long bat, long bowl, long s, long ns)
            throws Exception {
        String body = """
                {"inningsNumber":%d,"battingTeamId":%d,"bowlingTeamId":%d,
                 "strikerId":%d,"nonStrikerId":%d}""".formatted(no, bat, bowl, s, ns);
        return id(send(post("/api/matches/" + matchId + "/innings"), body)
                .andExpect(status().isCreated()));
    }

    private void selectBowler(long inningsId, long bowlerId) throws Exception {
        send(put("/api/innings/" + inningsId + "/bowler"),
                "{\"bowlerId\":" + bowlerId + "}").andExpect(status().is2xxSuccessful());
    }

    private ResultActions ball(long inningsId, long striker, long nonStriker, long bowler,
            String extra) throws Exception {
        String body = "{\"strikerId\":%d,\"nonStrikerId\":%d,\"bowlerId\":%d%s}"
                .formatted(striker, nonStriker, bowler, extra);
        return send(post("/api/innings/" + inningsId + "/deliveries"), body);
    }

    // ---------- tournaments ----------

    @Test
    void tournamentCrudAndValidation() throws Exception {
        long id = createTournament("T20");

        mvc.perform(get("/api/tournaments/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.format").value("T20"))
                .andExpect(jsonPath("$.dateRangeValid").doesNotExist());

        send(put("/api/tournaments/" + id), """
                {"name":"Renamed","location":"Goa","format":"ODI",
                 "startDate":"%s","endDate":"%s"}""".formatted(
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"));

        // end before start
        send(post("/api/tournaments"), """
                {"name":"X","location":"L","format":"T20",
                 "startDate":"%s","endDate":"%s"}""".formatted(
                LocalDate.now().plusDays(5), LocalDate.now().plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("End date must be on or after start date"));

        // past start date
        send(post("/api/tournaments"), """
                {"name":"X","location":"L","format":"T20",
                 "startDate":"2000-01-01","endDate":"2000-01-05"}""")
                .andExpect(status().isBadRequest());

        // missing fields
        send(post("/api/tournaments"), "{}").andExpect(status().isBadRequest());

        mvc.perform(delete("/api/tournaments/" + id).header("Authorization", adminAuth())).andExpect(status().isNoContent());
        mvc.perform(get("/api/tournaments/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(containsString("not found")));
    }

    @Test
    void deleteTournamentWithTeamsIsConflict() throws Exception {
        long tid = createTournament("T20");
        createTeam(tid, "Lions");
        mvc.perform(delete("/api/tournaments/" + tid).header("Authorization", adminAuth()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---------- error handling ----------

    @Test
    void errorResponsesAreConsistent() throws Exception {
        // malformed JSON
        send(post("/api/tournaments"), "{not json").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed or unreadable request body"));
        // wrong id type
        mvc.perform(get("/api/tournaments/abc")).andExpect(status().isBadRequest());
        // unknown parents -> 404 (previously 500)
        mvc.perform(get("/api/tournaments/999999/teams")).andExpect(status().isNotFound());
        mvc.perform(get("/api/teams/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/players/999999")).andExpect(status().isNotFound());
        // framework errors keep their own status
        mvc.perform(get("/api/does-not-exist")).andExpect(status().isNotFound());
        mvc.perform(patch("/api/tournaments").header("Authorization", adminAuth())).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void healthEndpoint() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    // ---------- teams / players ----------

    @Test
    void teamAndPlayerRules() throws Exception {
        long tid = createTournament("T20");
        long team = createTeam(tid, "Tigers");

        // duplicate name (case-insensitive) -> 409
        send(post("/api/tournaments/" + tid + "/teams"),
                "{\"name\":\"TIGERS\",\"shortName\":\"TG\",\"homeCity\":\"X\"}")
                .andExpect(status().isConflict());
        // blank fields
        send(post("/api/tournaments/" + tid + "/teams"), "{\"name\":\"\"}")
                .andExpect(status().isBadRequest());
        // same name in different tournament is fine
        createTeam(createTournament("T20"), "Tigers");

        send(post("/api/teams/" + team + "/players"),
                "{\"name\":\"\",\"role\":\"BATTER\",\"battingStyle\":\"RIGHT_HAND\"}")
                .andExpect(status().isBadRequest());
        long p = id(send(post("/api/teams/" + team + "/players"),
                "{\"name\":\"Ravi\",\"role\":\"batter\",\"battingStyle\":\"right_hand\"}")
                .andExpect(status().isCreated()));
        mvc.perform(get("/api/players/" + p)).andExpect(jsonPath("$.role").value("BATTER"));
        mvc.perform(get("/api/teams/" + team + "/players")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/tournaments/" + tid + "/teams")).andExpect(jsonPath("$", hasSize(1)));
    }

    // ---------- matches ----------

    @Test
    void matchValidationRules() throws Exception {
        long tid = createTournament("T20");
        long a = createTeam(tid, "A");
        long b = createTeam(tid, "B");
        long other = createTeam(createTournament("T20"), "Other");

        String base = "{\"matchName\":\"M\",\"format\":\"%s\",\"venue\":\"V\","
                + "\"matchDateTime\":\"" + java.time.LocalDateTime.now().plusDays(2) + "\","
                + "\"team1Id\":%d,\"team2Id\":%d%s}";
        String url = "/api/tournaments/" + tid + "/matches";

        send(post(url), base.formatted("T20", a, a, ",\"scheduledOvers\":20"))
                .andExpect(status().isBadRequest()); // same team
        send(post(url), base.formatted("T20", a, other, ",\"scheduledOvers\":20"))
                .andExpect(status().isBadRequest()); // foreign team
        send(post(url), base.formatted("ODI", a, b, ",\"scheduledOvers\":20"))
                .andExpect(status().isBadRequest()); // format mismatch
        send(post(url), base.formatted("T20", a, b, ",\"scheduledOvers\":21"))
                .andExpect(status().isBadRequest()); // overs too high
        send(post(url), base.formatted("T20", a, b, ""))
                .andExpect(status().isBadRequest()); // overs missing
        send(post(url), base.formatted("T20", a, 999999, ",\"scheduledOvers\":20"))
                .andExpect(status().isNotFound());

        long m = id(send(post(url), base.formatted("T20", a, b, ",\"scheduledOvers\":20"))
                .andExpect(status().isCreated()));
        mvc.perform(get("/api/matches/" + m))
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.currentOvers").value(20));
        mvc.perform(get(url)).andExpect(jsonPath("$", hasSize(1)));

        // rain-revised overs
        send(patch("/api/matches/" + m + "/overs"), "{\"revisedOvers\":10,\"reason\":\"RAIN\"}")
                .andExpect(status().isOk());
    }

    // ---------- full scoring flow ----------

    @Test
    void fullMatchFlowWithScoringRulesAndResult() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Alpha");
        long tb = createTeam(tid, "Beta");
        List<Long> a = createPlayers(ta, "A");
        List<Long> b = createPlayers(tb, "B");
        long match = createMatch(tid, ta, tb, "CUSTOM", 1);

        // validation of innings start
        startInningsExpect(match, 1, ta, ta, a.get(0), a.get(1), 400);        // same team
        startInningsExpect(match, 1, ta, tb, a.get(0), a.get(0), 400);        // same batter
        startInningsExpect(match, 1, ta, tb, a.get(0), b.get(1), 400);        // batter from other team
        startInningsExpect(match, 2, tb, ta, b.get(5), b.get(6), 409);        // skip innings 1

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("LIVE"));

        // no bowler chosen yet
        ball(in1, a.get(5), a.get(6), b.get(0), "").andExpect(status().isConflict());
        // batter can't be selected as bowler (wrong team)
        send(put("/api/innings/" + in1 + "/bowler"), "{\"bowlerId\":" + a.get(0) + "}")
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/innings/" + in1 + "/eligible-bowlers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));
        selectBowler(in1, b.get(0));

        // scoring rule validation
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"wideRuns\":1,\"batRuns\":2")
                .andExpect(status().isBadRequest());
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":7").andExpect(status().isBadRequest());
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"byeRuns\":1,\"legByeRuns\":1")
                .andExpect(status().isBadRequest());
        ball(in1, a.get(5), a.get(6), b.get(1), "").andExpect(status().isConflict()); // wrong bowler
        ball(in1, a.get(6), a.get(5), b.get(0), "").andExpect(status().isConflict()); // wrong batters
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"dismissalType\":\"BOWLED\"")
                .andExpect(status().isBadRequest()); // dismissal without wicket
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"wicket\":true,\"dismissalType\":\"BOWLED\"")
                .andExpect(status().isBadRequest()); // dismissed player missing

        // ball 1: wide (+1, not legal), ball 2: single, then 4 more legal balls
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"wideRuns\":1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legalDelivery").value(false))
                .andExpect(jsonPath("$.totalRuns").value(1));
        // single: strike rotates to a6
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":1").andExpect(status().isOk());
        // a6 bowled (wicket), incoming a7 required
        ball(in1, a.get(6), a.get(5), b.get(0),
                ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":" + a.get(6))
                .andExpect(status().isBadRequest()); // incoming batter missing
        ball(in1, a.get(6), a.get(5), b.get(0),
                ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":" + a.get(6)
                        + ",\"incomingBatterId\":" + a.get(7))
                .andExpect(status().isOk());
        // a6 cannot return
        ball(in1, a.get(7), a.get(5), b.get(0), ",\"batRuns\":4").andExpect(status().isOk());
        ball(in1, a.get(7), a.get(5), b.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        // 6th legal ball ends the over (legal: single, wicket, 4, 6 = 4; two more)
        ball(in1, a.get(7), a.get(5), b.get(0), ",\"batRuns\":0").andExpect(status().isOk());
        ball(in1, a.get(7), a.get(5), b.get(0), ",\"batRuns\":0").andExpect(status().isOk());
        // first innings ended after 1 over -> no more deliveries
        ball(in1, a.get(7), a.get(5), b.get(0), "").andExpect(status().isConflict());

        // innings 1: 1 (wide) + 1 + 0 + 4 + 6 = 12, 1 wicket, 6 legal balls
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.totalRuns").value(12))
                .andExpect(jsonPath("$.wickets").value(1))
                .andExpect(jsonPath("$.legalBalls").value(6))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/innings/" + in1 + "/scorecard/batting")).andExpect(status().isOk());
        mvc.perform(get("/api/innings/" + in1 + "/scorecard/bowling")).andExpect(status().isOk());
        mvc.perform(get("/api/innings/" + in1 + "/bowlers/" + b.get(0) + "/figures"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/innings/" + in1 + "/deliveries")).andExpect(jsonPath("$", hasSize(7)));

        // wrong team ordering for innings 2
        startInningsExpect(match, 2, ta, tb, a.get(0), a.get(1), 400);

        // innings 2: Beta chases 13, hits 6 + 6 + 1 for a win with wickets in hand
        long in2 = startInnings(match, 2, tb, ta, b.get(5), b.get(6));
        selectBowler(in2, a.get(0));
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":1").andExpect(status().isOk());

        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(tb))
                .andExpect(jsonPath("$.resultType").value("WON_BY_WICKETS"))
                .andExpect(jsonPath("$.resultSummary").value("Beta won by 10 wickets"));

        // standings updated
        mvc.perform(get("/api/teams/" + tb))
                .andExpect(jsonPath("$.matchesPlayed").value(1))
                .andExpect(jsonPath("$.matchesWon").value(1));
        mvc.perform(get("/api/teams/" + ta))
                .andExpect(jsonPath("$.matchesPlayed").value(1))
                .andExpect(jsonPath("$.matchesWon").value(0));

        // points table: winner first with 2 points and a positive net run rate
        mvc.perform(get("/api/tournaments/" + tid + "/standings"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].teamId").value(tb))
                .andExpect(jsonPath("$[0].points").value(2))
                .andExpect(jsonPath("$[0].won").value(1))
                .andExpect(jsonPath("$[0].netRunRate").value(org.hamcrest.Matchers.greaterThan(0.0)))
                .andExpect(jsonPath("$[1].teamId").value(ta))
                .andExpect(jsonPath("$[1].points").value(0))
                .andExpect(jsonPath("$[1].lost").value(1))
                .andExpect(jsonPath("$[1].netRunRate").value(org.hamcrest.Matchers.lessThan(0.0)));
        mvc.perform(get("/api/tournaments/" + tid))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // completed match: no more innings, overs revision refused
        startInningsExpect(match, 3, ta, tb, a.get(0), a.get(1), 409);
        send(patch("/api/matches/" + match + "/overs"), "{\"revisedOvers\":1,\"reason\":\"RAIN\"}")
                .andExpect(status().is4xxClientError());
    }

    @Test
    void bowlerCannotBowlConsecutiveOversAndOverEndsRotateStrike() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Gamma");
        long tb = createTeam(tid, "Delta");
        List<Long> a = createPlayers(ta, "G");
        List<Long> b = createPlayers(tb, "D");
        long match = createMatch(tid, ta, tb, "CUSTOM", 3);

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        for (int i = 0; i < 6; i++) {
            ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":0")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.overFinished").value(i == 5));
        }
        // over finished: next delivery blocked until a new bowler is chosen
        ball(in1, a.get(6), a.get(5), b.get(0), "").andExpect(status().isConflict());
        send(put("/api/innings/" + in1 + "/bowler"), "{\"bowlerId\":" + b.get(0) + "}")
                .andExpect(status().isBadRequest());
        selectBowler(in1, b.get(1));
        // strike rotated at the end of the over
        ball(in1, a.get(6), a.get(5), b.get(1), ",\"batRuns\":2").andExpect(status().isOk());
        // eligible list not available when no change is required
        mvc.perform(get("/api/innings/" + in1 + "/eligible-bowlers")).andExpect(status().isConflict());
    }

    private long createMatchWithRules(long tid, long t1, long t2, int overs, String rules)
            throws Exception {
        String body = """
                {"matchName":"M","format":"CUSTOM","venue":"Ground",
                 "matchDateTime":"%s","team1Id":%d,"team2Id":%d,
                 "scheduledOvers":%d,%s}""".formatted(
                java.time.LocalDateTime.now().plusDays(2), t1, t2, overs, rules);
        return id(send(post("/api/tournaments/" + tid + "/matches"), body)
                .andExpect(status().isCreated()));
    }

    private void bowlOver(long innings, long s, long ns, long bowler) throws Exception {
        for (int i = 0; i < 6; i++) {
            ball(innings, s, ns, bowler, ",\"batRuns\":0").andExpect(status().isOk());
        }
    }

    @Test
    void configurableMatchRulesAreEnforcedAndLocked() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Eps");
        long tb = createTeam(tid, "Zet");
        List<Long> a = createPlayers(ta, "E");
        List<Long> b = createPlayers(tb, "Z");

        // defaults: custom 10 overs -> 2 per bowler, consecutive restriction on
        long m0 = createMatch(tid, ta, tb, "CUSTOM", 10);
        mvc.perform(get("/api/matches/" + m0))
                .andExpect(jsonPath("$.maxOversPerBowler").value(2))
                .andExpect(jsonPath("$.consecutiveOverRestriction").value(true));

        // invalid: per-bowler limit above total overs
        send(post("/api/tournaments/" + tid + "/matches"), """
                {"matchName":"M","format":"CUSTOM","venue":"G","matchDateTime":"%s",
                 "team1Id":%d,"team2Id":%d,"scheduledOvers":3,"maxOversPerBowler":4}"""
                .formatted(java.time.LocalDateTime.now().plusDays(2), ta, tb))
                .andExpect(status().isBadRequest());

        // 1 over per bowler, consecutive restriction off
        long m1 = createMatchWithRules(tid, ta, tb, 3,
                "\"maxOversPerBowler\":1,\"consecutiveOverRestriction\":false");
        long in1 = startInnings(m1, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        bowlOver(in1, a.get(5), a.get(6), b.get(0));
        // quota reached: same bowler rejected even though consecutive rule is off
        send(put("/api/innings/" + in1 + "/bowler"), "{\"bowlerId\":" + b.get(0) + "}")
                .andExpect(status().isBadRequest());

        // rules are locked once the match has started
        send(patch("/api/matches/" + m1 + "/rules"), "{\"maxOversPerBowler\":2}")
                .andExpect(status().isConflict());
        // but editable while still scheduled
        send(patch("/api/matches/" + m0 + "/rules"),
                "{\"maxOversPerBowler\":3,\"consecutiveOverRestriction\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxOversPerBowler").value(3))
                .andExpect(jsonPath("$.consecutiveOverRestriction").value(false));
    }

    private String runOut(long dismissed, long fielder, long incoming, String end, boolean crossed) {
        return ",\"wicket\":true,\"dismissalType\":\"RUN_OUT\",\"dismissedPlayerId\":" + dismissed
                + ",\"fielderId\":" + fielder + ",\"incomingBatterId\":" + incoming
                + ",\"runOutEnd\":\"" + end + "\",\"battersCrossed\":" + crossed;
    }

    private void assertCrease(long innings, long match, long striker, long nonStriker) throws Exception {
        mvc.perform(get("/api/matches/" + match + "/innings/" + innings))
                .andExpect(jsonPath("$.strikerId").value(striker))
                .andExpect(jsonPath("$.nonStrikerId").value(nonStriker));
    }

    @Test
    void runOutPositionsFollowEndAndCrossing() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Eta");
        long tb = createTeam(tid, "Theta");
        List<Long> a = createPlayers(ta, "H");
        List<Long> b = createPlayers(tb, "J");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        long fielder = b.get(2);

        // 1 run completed, then a6 (now at striker's end) is run out at the
        // bowler's end after crossing: survivor a5 faces, a7 is non-striker
        ball(in1, a.get(5), a.get(6), b.get(0),
                ",\"batRuns\":1" + runOut(a.get(6), fielder, a.get(7), "NON_STRIKER_END", true))
                .andExpect(status().isOk());
        assertCrease(in1, match, a.get(5), a.get(7));

        // striker sent back and run out at his own end, not crossed: new batter faces
        ball(in1, a.get(5), a.get(7), b.get(0),
                runOut(a.get(5), fielder, a.get(8), "STRIKER_END", false))
                .andExpect(status().isOk());
        assertCrease(in1, match, a.get(8), a.get(7));

        // dismissed batter inconsistent with end/crossing is rejected, state unchanged
        ball(in1, a.get(8), a.get(7), b.get(0),
                runOut(a.get(7), fielder, a.get(9), "STRIKER_END", false))
                .andExpect(status().isBadRequest());
        assertCrease(in1, match, a.get(8), a.get(7));

        // non-striker run out at the bowler's end, not crossed: striker keeps strike
        ball(in1, a.get(8), a.get(7), b.get(0),
                runOut(a.get(7), fielder, a.get(9), "NON_STRIKER_END", false))
                .andExpect(status().isOk());
        assertCrease(in1, match, a.get(8), a.get(9));

        // wide with one extra run run: batters crossed, strike rotates
        ball(in1, a.get(8), a.get(9), b.get(0), ",\"wideRuns\":2").andExpect(status().isOk());
        assertCrease(in1, match, a.get(9), a.get(8));

        // runs cannot be recorded with a caught dismissal
        ball(in1, a.get(9), a.get(8), b.get(0),
                ",\"batRuns\":1,\"wicket\":true,\"dismissalType\":\"CAUGHT\",\"dismissedPlayerId\":"
                        + a.get(9) + ",\"fielderId\":" + fielder + ",\"incomingBatterId\":" + a.get(10))
                .andExpect(status().isBadRequest());
    }

    @Test
    void matchLifecycleOversRevisionAndCancellation() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Iota");
        long tb = createTeam(tid, "Kappa");
        List<Long> a = createPlayers(ta, "I");
        List<Long> b = createPlayers(tb, "K");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("SCHEDULED"));

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("LIVE"));
        // the same innings number cannot be started twice
        send(post("/api/matches/" + match + "/innings"), """
                {"inningsNumber":1,"battingTeamId":%d,"bowlingTeamId":%d,
                 "strikerId":%d,"nonStrikerId":%d}""".formatted(ta, tb, a.get(5), a.get(6)))
                .andExpect(status().isConflict());

        // reducing overs updates the innings already in progress
        send(patch("/api/matches/" + match + "/overs"), "{\"revisedOvers\":3,\"reason\":\"RAIN\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentOvers").value(3));
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.oversLimit").value(3));

        // cannot reduce to the overs already bowled
        selectBowler(in1, b.get(0));
        bowlOver(in1, a.get(5), a.get(6), b.get(0));
        send(patch("/api/matches/" + match + "/overs"), "{\"revisedOvers\":1,\"reason\":\"RAIN\"}")
                .andExpect(status().isBadRequest());

        // cancelling a live match ends the innings and records a no-result
        send(post("/api/matches/" + match + "/cancel"), "{\"reason\":\"Rain\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.resultSummary").value("Match cancelled: Rain"))
                .andExpect(jsonPath("$.winnerTeamId").doesNotExist());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/teams/" + ta))
                .andExpect(jsonPath("$.matchesPlayed").value(1))
                .andExpect(jsonPath("$.noResults").value(1))
                .andExpect(jsonPath("$.points").value(1))
                .andExpect(jsonPath("$.matchesWon").value(0));

        // nothing further can happen on a cancelled match
        send(post("/api/matches/" + match + "/cancel"), null).andExpect(status().isConflict());
        send(post("/api/matches/" + match + "/innings"), """
                {"inningsNumber":2,"battingTeamId":%d,"bowlingTeamId":%d,
                 "strikerId":%d,"nonStrikerId":%d}""".formatted(tb, ta, b.get(5), b.get(6)))
                .andExpect(status().isConflict());
        ball(in1, a.get(5), a.get(6), b.get(1), "").andExpect(status().isConflict());

        // a scheduled match can be cancelled without a reason
        long m2 = createMatch(tid, ta, tb, "CUSTOM", 5);
        send(post("/api/matches/" + m2 + "/cancel"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultSummary").value("Match cancelled"));
    }

    @Test
    void tournamentStatusAndMinimumTeamSize() throws Exception {
        long tid = createTournament("CUSTOM");
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("UPCOMING"));
        long ta = createTeam(tid, "Lambda");
        long tb = createTeam(tid, "Mu");
        List<Long> a = createPlayers(ta, "L");
        // Mu has no players: the match cannot start
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("UPCOMING"));
        startInningsExpect(match, 1, ta, tb, a.get(0), a.get(1), 409);

        List<Long> b = createPlayers(tb, "M");
        startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("ONGOING"));
        send(post("/api/matches/" + match + "/cancel"), null).andExpect(status().isOk());
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    private void penaltyThenDots(long innings, long s, long ns, long bowler, int penalty) throws Exception {
        ball(innings, s, ns, bowler, ",\"penaltyRuns\":" + penalty).andExpect(status().isOk());
        for (int i = 0; i < 5; i++) {
            ball(innings, s, ns, bowler, ",\"batRuns\":0").andExpect(status().isOk());
        }
    }

    @Test
    void shortenedSecondInningsGetsAScaledTarget() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Nu");
        long tb = createTeam(tid, "Xi");
        List<Long> a = createPlayers(ta, "N");
        List<Long> b = createPlayers(tb, "X");
        long match = createMatch(tid, ta, tb, "CUSTOM", 2);

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        penaltyThenDots(in1, a.get(5), a.get(6), b.get(0), 20);
        selectBowler(in1, b.get(1));
        bowlOver(in1, a.get(6), a.get(5), b.get(1));
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.totalRuns").value(20));

        // rain: 2 overs -> 1 over; 20 runs in 2 overs scales to a target of 11
        send(patch("/api/matches/" + match + "/overs"), "{\"revisedOvers\":1,\"reason\":\"RAIN\"}")
                .andExpect(status().isOk());
        long in2 = startInnings(match, 2, tb, ta, b.get(5), b.get(6));
        mvc.perform(get("/api/matches/" + match + "/innings/" + in2))
                .andExpect(jsonPath("$.target").value(11))
                .andExpect(jsonPath("$.oversLimit").value(1));
        selectBowler(in2, a.get(0));
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"penaltyRuns\":10").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("LIVE"));
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":1").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(tb))
                .andExpect(jsonPath("$.resultSummary").value(containsString("revised target 11")));
    }

    @Test
    void tiedMatchIsDecidedBySuperOver() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Omicron");
        long tb = createTeam(tid, "Pi");
        List<Long> a = createPlayers(ta, "O");
        List<Long> b = createPlayers(tb, "P");
        long match = createMatchWithRules(tid, ta, tb, 1, "\"superOverEnabled\":true");

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        penaltyThenDots(in1, a.get(5), a.get(6), b.get(0), 5);

        // a super over is not allowed until the match is tied
        startInningsExpect(match, 3, tb, ta, b.get(5), b.get(6), 409);

        long in2 = startInnings(match, 2, tb, ta, b.get(5), b.get(6));
        selectBowler(in2, a.get(0));
        penaltyThenDots(in2, b.get(5), b.get(6), a.get(0), 5);

        // tied: the match stays live, waiting for the super over
        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("LIVE"))
                .andExpect(jsonPath("$.resultType").doesNotExist());

        // the side that batted second bats first in the super over
        startInningsExpect(match, 3, ta, tb, a.get(5), a.get(6), 400);
        long s1 = startInnings(match, 3, tb, ta, b.get(5), b.get(6));
        mvc.perform(get("/api/matches/" + match + "/innings/" + s1))
                .andExpect(jsonPath("$.superOver").value(true))
                .andExpect(jsonPath("$.oversLimit").value(1));
        selectBowler(s1, a.get(1));
        penaltyThenDots(s1, b.get(5), b.get(6), a.get(1), 10);

        long s2 = startInnings(match, 4, ta, tb, a.get(5), a.get(6));
        mvc.perform(get("/api/matches/" + match + "/innings/" + s2))
                .andExpect(jsonPath("$.target").value(11));
        selectBowler(s2, b.get(1));
        penaltyThenDots(s2, a.get(5), a.get(6), b.get(1), 5);

        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(tb))
                .andExpect(jsonPath("$.resultType").value("WON_BY_SUPER_OVER"))
                .andExpect(jsonPath("$.resultSummary").value(containsString("super over")));
        // super over runs do not affect net run rate (5 off 6 balls each: level)
        mvc.perform(get("/api/tournaments/" + tid + "/standings"))
                .andExpect(jsonPath("$[0].teamId").value(tb))
                .andExpect(jsonPath("$[0].points").value(2))
                .andExpect(jsonPath("$[0].netRunRate").value(0.0));

        // super overs cannot be enabled when the rule is off
        long plain = createMatch(tid, ta, tb, "CUSTOM", 1);
        startInningsExpect(plain, 3, tb, ta, b.get(5), b.get(6), 400);
    }

    @Test
    void followOnIsEnforcedOnlyWithA200RunLead() throws Exception {
        long[] t = startTest("F");
        List<Long> a = createPlayers(t[1], "TAF_");
        List<Long> b = createPlayers(t[2], "TBF_");
        long match = t[3];

        send(post("/api/matches/" + match + "/follow-on"), null).andExpect(status().isConflict());

        long i1 = startInnings(match, 1, t[1], t[2], a.get(5), a.get(6));
        selectBowler(i1, b.get(0));
        ball(i1, a.get(5), a.get(6), b.get(0), ",\"penaltyRuns\":195").andExpect(status().isOk());
        send(post("/api/matches/" + match + "/innings/" + i1 + "/declare"), null).andExpect(status().isOk());
        long i2 = startInnings(match, 2, t[2], t[1], b.get(5), b.get(6));
        selectBowler(i2, a.get(0));
        send(post("/api/matches/" + match + "/innings/" + i2 + "/declare"), null).andExpect(status().isOk());

        // lead of 195 is not enough
        send(post("/api/matches/" + match + "/follow-on"), null).andExpect(status().isBadRequest());
    }

    @Test
    void followOnLetsTheSameSideBatAgainAndDecidesTheResult() throws Exception {
        long[] t = startTest("G");
        List<Long> a = createPlayers(t[1], "TAG_");
        List<Long> b = createPlayers(t[2], "TBG_");
        long match = t[3];

        long i1 = startInnings(match, 1, t[1], t[2], a.get(5), a.get(6));
        selectBowler(i1, b.get(0));
        ball(i1, a.get(5), a.get(6), b.get(0), ",\"penaltyRuns\":200").andExpect(status().isOk());
        send(post("/api/matches/" + match + "/innings/" + i1 + "/declare"), null).andExpect(status().isOk());
        long i2 = startInnings(match, 2, t[2], t[1], b.get(5), b.get(6));
        selectBowler(i2, a.get(0));

        // not yet allowed: the second innings is still in progress
        send(post("/api/matches/" + match + "/follow-on"), null).andExpect(status().isConflict());
        send(post("/api/matches/" + match + "/innings/" + i2 + "/declare"), null).andExpect(status().isOk());

        send(post("/api/matches/" + match + "/follow-on"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followOnEnforced").value(true));
        send(post("/api/matches/" + match + "/follow-on"), null).andExpect(status().isConflict());

        // normal alternation is now wrong: the follow-on side bats straight away
        startInningsExpect(match, 3, t[1], t[2], a.get(5), a.get(6), 400);
        long i3 = startInnings(match, 3, t[2], t[1], b.get(5), b.get(6));
        send(post("/api/matches/" + match + "/innings/" + i3 + "/declare"), null).andExpect(status().isOk());

        // B made 0 + 0 against A's 200: A wins by an innings and 200 runs
        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(t[1]))
                .andExpect(jsonPath("$.resultType").value("WON_BY_INNINGS_AND_RUNS"))
                .andExpect(jsonPath("$.resultSummary").value(containsString("innings and 200 runs")));
    }

    @Test
    void tiedMatchHasNoWinner() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Eps");
        long tb = createTeam(tid, "Zeta");
        List<Long> a = createPlayers(ta, "E");
        List<Long> b = createPlayers(tb, "Z");
        long match = createMatch(tid, ta, tb, "CUSTOM", 1);

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        for (int i = 0; i < 5; i++) {
            ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":0").andExpect(status().isOk());
        }
        long in2 = startInnings(match, 2, tb, ta, b.get(5), b.get(6));
        selectBowler(in2, a.get(0));
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        for (int i = 0; i < 5; i++) {
            ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":0").andExpect(status().isOk());
        }
        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.resultType").value("TIE"))
                .andExpect(jsonPath("$.winnerTeamId").doesNotExist());
        mvc.perform(get("/api/teams/" + ta)).andExpect(jsonPath("$.matchesWon").value(0));
        mvc.perform(get("/api/teams/" + ta)).andExpect(jsonPath("$.matchesPlayed").value(1));
    }

    // ---------- player roles ----------

    @Test
    void playerRolesAreNormalisedAndValidated() throws Exception {
        long tid = createTournament("T20");
        long team = createTeam(tid, "Roles");
        String[][] inputs = {
                {"All Rounder", "ALL_ROUNDER"}, {"all-rounder", "ALL_ROUNDER"},
                {"Allrounder", "ALL_ROUNDER"}, {"Batsman", "BATTER"},
                {"Wicket Keeper", "WICKET_KEEPER"}, {"bowler", "BOWLER"}};
        for (String[] in : inputs) {
            long p = id(send(post("/api/teams/" + team + "/players"),
                    "{\"name\":\"P\",\"role\":\"%s\",\"battingStyle\":\"Right Hand\"}"
                            .formatted(in[0]))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.role").value(in[1]))
                    .andExpect(jsonPath("$.battingStyle").value("RIGHT_HAND")));
            mvc.perform(get("/api/players/" + p)).andExpect(jsonPath("$.role").value(in[1]));
        }
        send(post("/api/teams/" + team + "/players"),
                "{\"name\":\"P\",\"role\":\"Coach\",\"battingStyle\":\"RIGHT_HAND\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void allRounderEnteredWithSpaceIsEligibleToBowl() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Bat");
        long tb = createTeam(tid, "Bowl");
        List<Long> a = createPlayers(ta, "X");
        for (int i = 1; i <= 10; i++) {
            send(post("/api/teams/" + tb + "/players"),
                    "{\"name\":\"Bt" + i + "\",\"role\":\"BATTER\",\"battingStyle\":\"RIGHT_HAND\"}")
                    .andExpect(status().isCreated());
        }
        long ar = id(send(post("/api/teams/" + tb + "/players"),
                "{\"name\":\"AR\",\"role\":\"All Rounder\",\"battingStyle\":\"RIGHT_HAND\"}")
                .andExpect(status().isCreated()));
        long match = createMatch(tid, ta, tb, "CUSTOM", 2);
        long in1 = startInnings(match, 1, ta, tb, a.get(0), a.get(1));
        mvc.perform(get("/api/innings/" + in1 + "/eligible-bowlers"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].playerId").value(ar));
    }

    // ---------- no-ball byes / penalty runs ----------

    @Test
    void byesLegByesAndPenaltyRunsAreScoredCorrectly() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "P1");
        long tb = createTeam(tid, "P2");
        List<Long> a = createPlayers(ta, "Q");
        List<Long> b = createPlayers(tb, "R");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));

        // no-ball + 1 bye: 2 runs, not a legal ball, strike rotates
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"noBallRuns\":1,\"byeRuns\":1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRuns").value(2))
                .andExpect(jsonPath("$.legalDelivery").value(false));
        // no-ball + 1 leg-bye with strike now on a6; rotates back
        ball(in1, a.get(6), a.get(5), b.get(0), ",\"noBallRuns\":1,\"legByeRuns\":1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRuns").value(2));
        // no-ball + 2 byes: even, no rotation (a5 stays on strike)
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"noBallRuns\":1,\"byeRuns\":2")
                .andExpect(status().isOk());
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":0").andExpect(status().isOk());

        // still invalid combinations
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"noBallRuns\":1,\"byeRuns\":1,\"legByeRuns\":1")
                .andExpect(status().isBadRequest());
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"wideRuns\":1,\"byeRuns\":1")
                .andExpect(status().isBadRequest());

        // penalty runs: multiples of five only
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"penaltyRuns\":3").andExpect(status().isBadRequest());
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":1,\"penaltyRuns\":5")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRuns").value(6))
                .andExpect(jsonPath("$.legalDelivery").value(true));

        // totals: 2 + 2 + 3 + 0 + 6 = 13; legal balls = 2
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.totalRuns").value(13))
                .andExpect(jsonPath("$.legalBalls").value(2));
        // bowler is charged only the no-balls (3) and the bat run (1) - not byes/leg-byes/penalty
        mvc.perform(get("/api/innings/" + in1 + "/bowlers/" + b.get(0) + "/figures"))
                .andExpect(jsonPath("$.runsConceded").value(4));
    }

    // ---------- Test matches ----------

    private long[] startTest(String suffix) throws Exception {
        long tid = createTournament("TEST");
        long ta = createTeam(tid, "TA" + suffix);
        long tb = createTeam(tid, "TB" + suffix);
        return new long[] {tid, ta, tb, createMatch(tid, ta, tb, "TEST", null)};
    }

    private void score(long innings, long s, long ns, long bowler, int runs) throws Exception {
        ball(innings, s, ns, bowler, ",\"batRuns\":" + runs).andExpect(status().isOk());
    }

    @Test
    void testMatchWonByAnInnings() throws Exception {
        long[] t = startTest("1");
        List<Long> a = createPlayers(t[1], "TA1_");
        List<Long> b = createPlayers(t[2], "TB1_");
        long match = t[3];

        long i1 = startInnings(match, 1, t[1], t[2], a.get(5), a.get(6));
        selectBowler(i1, b.get(0));
        score(i1, a.get(5), a.get(6), b.get(0), 6);
        send(post("/api/matches/" + match + "/innings/" + i1 + "/declare"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.declared").value(true));
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("LIVE"));

        long i2 = startInnings(match, 2, t[2], t[1], b.get(5), b.get(6));
        selectBowler(i2, a.get(0));
        score(i2, b.get(5), b.get(6), a.get(0), 6);
        score(i2, b.get(5), b.get(6), a.get(0), 6);
        // no target in a Test: innings continues beyond the first innings total
        send(post("/api/matches/" + match + "/innings/" + i2 + "/declare"), null).andExpect(status().isOk());

        long i3 = startInnings(match, 3, t[1], t[2], a.get(5), a.get(6));
        send(post("/api/matches/" + match + "/innings/" + i3 + "/declare"), null).andExpect(status().isOk());

        // A: 6 + 0 = 6, B: 12 -> B wins by an innings and 6 runs
        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(t[2]))
                .andExpect(jsonPath("$.resultType").value("WON_BY_INNINGS_AND_RUNS"))
                .andExpect(jsonPath("$.resultSummary").value(containsString("innings and 6 runs")));
        mvc.perform(get("/api/teams/" + t[2])).andExpect(jsonPath("$.matchesWon").value(1));
    }

    @Test
    void testMatchChaseInFourthInningsEndsAtTarget() throws Exception {
        long[] t = startTest("2");
        List<Long> a = createPlayers(t[1], "TA2_");
        List<Long> b = createPlayers(t[2], "TB2_");
        long match = t[3];

        long i1 = startInnings(match, 1, t[1], t[2], a.get(5), a.get(6));
        selectBowler(i1, b.get(0));
        score(i1, a.get(5), a.get(6), b.get(0), 6);
        score(i1, a.get(5), a.get(6), b.get(0), 4);
        send(post("/api/matches/" + match + "/innings/" + i1 + "/declare"), null).andExpect(status().isOk());

        long i2 = startInnings(match, 2, t[2], t[1], b.get(5), b.get(6));
        selectBowler(i2, a.get(0));
        score(i2, b.get(5), b.get(6), a.get(0), 2);
        send(post("/api/matches/" + match + "/innings/" + i2 + "/declare"), null).andExpect(status().isOk());

        long i3 = startInnings(match, 3, t[1], t[2], a.get(5), a.get(6));
        send(post("/api/matches/" + match + "/innings/" + i3 + "/declare"), null).andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("LIVE"));

        // B needs more than 10 - 2 = 8 more runs (total > 10)
        long i4 = startInnings(match, 4, t[2], t[1], b.get(5), b.get(6));
        selectBowler(i4, a.get(1));
        score(i4, b.get(5), b.get(6), a.get(1), 6);
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("LIVE"));
        score(i4, b.get(5), b.get(6), a.get(1), 4); // 2 + 10 = 12 > 10

        mvc.perform(get("/api/matches/" + match))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(t[2]))
                .andExpect(jsonPath("$.resultType").value("WON_BY_WICKETS"))
                .andExpect(jsonPath("$.resultSummary").value("TB2 won by 10 wickets"));
        // fourth innings cannot be declared
        send(post("/api/matches/" + match + "/innings/" + i4 + "/declare"), null)
                .andExpect(status().isConflict());
    }

    @Test
    void testMatchDrawAndDeclareRules() throws Exception {
        long[] t = startTest("3");
        List<Long> a = createPlayers(t[1], "TA3_");
        List<Long> b = createPlayers(t[2], "TB3_");
        long match = t[3];

        // not live yet
        send(post("/api/matches/" + match + "/draw"), null).andExpect(status().isConflict());

        long i1 = startInnings(match, 1, t[1], t[2], a.get(5), a.get(6));
        selectBowler(i1, b.get(0));
        score(i1, a.get(5), a.get(6), b.get(0), 4);

        send(post("/api/matches/" + match + "/draw"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.resultType").value("DRAW"))
                .andExpect(jsonPath("$.winnerTeamId").doesNotExist());
        mvc.perform(get("/api/matches/" + match + "/innings/" + i1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/teams/" + t[1]))
                .andExpect(jsonPath("$.matchesPlayed").value(1))
                .andExpect(jsonPath("$.matchesWon").value(0));
        // already completed
        send(post("/api/matches/" + match + "/draw"), null).andExpect(status().isConflict());
    }

    @Test
    void limitedOversRulesForDeclareDrawAndInningsCount() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "LA");
        long tb = createTeam(tid, "LB");
        List<Long> a = createPlayers(ta, "LA_");
        List<Long> b = createPlayers(tb, "LB_");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        long i1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));

        send(post("/api/matches/" + match + "/innings/" + i1 + "/declare"), null)
                .andExpect(status().isConflict());
        send(post("/api/matches/" + match + "/draw"), null).andExpect(status().isConflict());
        startInningsExpect(match, 3, ta, tb, a.get(0), a.get(1), 400);
        send(post("/api/matches/999999/draw"), null).andExpect(status().isNotFound());
    }

    private void startInningsExpect(long matchId, int no, long bat, long bowl, long s, long ns,
            int expected) throws Exception {
        String body = """
                {"inningsNumber":%d,"battingTeamId":%d,"bowlingTeamId":%d,
                 "strikerId":%d,"nonStrikerId":%d}""".formatted(no, bat, bowl, s, ns);
        assertEquals(expected,
                send(post("/api/matches/" + matchId + "/innings"), body)
                        .andReturn().getResponse().getStatus());
    }
}
