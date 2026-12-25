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
    private static long num(Object o) {
        Object v = o instanceof java.util.List<?> l ? l.get(0) : o;
        return ((Number) v).longValue();
    }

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
        String reg = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        // pending accounts cannot log in until an admin approves them
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        long userId = num(JsonPath.read(mvc.perform(get("/api/admin/users")
                .header("Authorization", adminAuth())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(),
                "$[?(@.username=='" + user + "')].id"));
        send(patch("/api/admin/users/" + userId), "{\"status\":\"ACTIVE\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("SCORER"));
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

    /** The cancel request: a reason plus the test administrator's user ID and password. */
    private static String cancelBody(String reason) {
        return "{\"reason\":\"" + reason + "\",\"adminUsername\":\"testadmin\",\"adminPassword\":\"testadmin-pass\"}";
    }

    @Test
    void abandoningAMatchNeedsAReasonAndAnAdministratorsCredentials() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Ab1");
        long tb = createTeam(tid, "Ab2");
        createPlayers(ta, "AA");
        createPlayers(tb, "AB");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        String url = "/api/matches/" + match + "/cancel";
        String creds = ",\"adminUsername\":\"%s\",\"adminPassword\":\"%s\"}";

        // a reason and both credentials are required
        send(post(url), "{\"adminUsername\":\"testadmin\",\"adminPassword\":\"testadmin-pass\"}").andExpect(status().isBadRequest());
        send(post(url), "{\"reason\":\"Rain\"}").andExpect(status().isBadRequest());
        send(post(url), "{\"reason\":\"Rain\",\"adminUsername\":\"testadmin\"}").andExpect(status().isBadRequest());

        // wrong credentials are refused with 403 (not 401, so the logged-in session stays valid)
        send(post(url), ("{\"reason\":\"Rain\"" + creds).formatted("nobody", "whatever")).andExpect(status().isForbidden());
        send(post(url), ("{\"reason\":\"Rain\"" + creds).formatted("testadmin", "wrong-password")).andExpect(status().isForbidden());

        // a scorer's own, correct credentials are not enough: it has to be an administrator
        String scorer = "cancelscorer" + SEQ.incrementAndGet();
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + scorer + "\",\"password\":\"password123\"}")).andExpect(status().isCreated());
        long scorerId = num(JsonPath.read(mvc.perform(get("/api/admin/users").header("Authorization", adminAuth()))
                .andReturn().getResponse().getContentAsString(), "$[?(@.username=='" + scorer + "')].id"));
        send(patch("/api/admin/users/" + scorerId), "{\"status\":\"ACTIVE\"}").andExpect(status().isOk());
        send(post(url), ("{\"reason\":\"Rain\"" + creds).formatted(scorer, "password123")).andExpect(status().isForbidden());

        // none of the failed attempts cancelled the match
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.cancelReason").doesNotExist());

        // the right administrator credentials cancel it, and the reason is public
        send(post(url), cancelBody("Heavy rain, pitch unplayable")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Heavy rain, pitch unplayable"));
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.cancelReason").value("Heavy rain, pitch unplayable"));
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

    // ---------- two-step wicket: the next batter is chosen after the wicket ----------

    private void chooseBatter(long inningsId, long batterId, int expected) throws Exception {
        send(put("/api/innings/" + inningsId + "/batter"), "{\"batterId\":" + batterId + "}")
                .andExpect(status().is(expected));
    }

    @Test
    void wicketCanBeRecordedBeforeTheNextBatterIsChosen() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Phi");
        long tb = createTeam(tid, "Chi");
        List<Long> a = createPlayers(ta, "PH");
        List<Long> b = createPlayers(tb, "CH");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        long in1 = startInnings(match, 1, ta, tb, a.get(0), a.get(1));
        selectBowler(in1, b.get(0));

        // Bowled: no incoming batter needed, the striker's end is left empty.
        ball(in1, a.get(0), a.get(1), b.get(0),
                ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":" + a.get(0))
                .andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.wickets").value(1))
                .andExpect(jsonPath("$.batterSelectionRequired").value(true))
                .andExpect(jsonPath("$.strikerId").doesNotExist())
                .andExpect(jsonPath("$.nonStrikerId").value(a.get(1)));

        // Nothing else can be scored until a batter is chosen.
        ball(in1, a.get(2), a.get(1), b.get(0), "").andExpect(status().isConflict());
        send(post("/api/innings/" + in1 + "/retire"),
                "{\"batterId\":" + a.get(1) + ",\"type\":\"RETIRED_HURT\",\"incomingBatterId\":" + a.get(2) + "}")
                .andExpect(status().isConflict());

        // Invalid choices.
        chooseBatter(in1, a.get(1), 400);   // already at the crease
        chooseBatter(in1, a.get(0), 400);   // already dismissed
        chooseBatter(in1, b.get(3), 400);   // other team
        chooseBatter(in1, 999999, 404);

        chooseBatter(in1, a.get(2), 200);
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.batterSelectionRequired").value(false))
                .andExpect(jsonPath("$.strikerId").value(a.get(2)))
                .andExpect(jsonPath("$.nonStrikerId").value(a.get(1)));

        // No second pick, and scoring resumes.
        chooseBatter(in1, a.get(3), 409);
        ball(in1, a.get(2), a.get(1), b.get(0), ",\"batRuns\":1").andExpect(status().isOk());
    }

    @Test
    void pendingWicketHandlesNonStrikerRunOutAndUndo() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Psi");
        long tb = createTeam(tid, "Omega");
        List<Long> a = createPlayers(ta, "PS");
        List<Long> b = createPlayers(tb, "OM");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        long in1 = startInnings(match, 1, ta, tb, a.get(0), a.get(1));
        selectBowler(in1, b.get(0));

        // Non-striker run out at the non-striker's end with no run completed.
        ball(in1, a.get(0), a.get(1), b.get(0),
                ",\"wicket\":true,\"dismissalType\":\"RUN_OUT\",\"dismissedPlayerId\":" + a.get(1)
                + ",\"fielderId\":" + b.get(2) + ",\"runOutEnd\":\"NON_STRIKER_END\"")
                .andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.batterSelectionRequired").value(true))
                .andExpect(jsonPath("$.strikerId").value(a.get(0)))
                .andExpect(jsonPath("$.nonStrikerId").doesNotExist());

        // Undo puts both batters back and clears the wait.
        send(delete("/api/innings/" + in1 + "/deliveries/last"), null);
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.wickets").value(0))
                .andExpect(jsonPath("$.batterSelectionRequired").value(false))
                .andExpect(jsonPath("$.strikerId").value(a.get(0)))
                .andExpect(jsonPath("$.nonStrikerId").value(a.get(1)));
    }

    // ---------- matches across tournaments ----------

    @Test
    void matchesCanBeListedByStatusAcrossTournaments() throws Exception {
        long t1 = createTournament("T20");
        long a = createTeam(t1, "LiveA");
        long b = createTeam(t1, "LiveB");
        List<Long> pa = createPlayers(a, "la");
        createPlayers(b, "lb");
        long live = createMatch(t1, a, b, "T20", 2);
        startInnings(live, 1, a, b, pa.get(0), pa.get(1));

        long t2 = createTournament("T20");
        long scheduled = createMatch(t2,
                createTeam(t2, "LaterA"), createTeam(t2, "LaterB"), "T20", 2);

        // public, filtered by status
        mvc.perform(get("/api/matches?status=LIVE")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + live + ")]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.id==" + scheduled + ")]", hasSize(0)))
                .andExpect(jsonPath("$[?(@.status!='LIVE')]", hasSize(0)));

        // no filter returns every tournament's matches
        mvc.perform(get("/api/matches")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + live + ")]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.id==" + scheduled + ")]", hasSize(1)));

        mvc.perform(get("/api/matches?page=0&size=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/matches?status=NOPE")).andExpect(status().isBadRequest());
    }

    @Autowired
    private com.cricket.tournament.repository.TournamentRepository tournaments;

    @Test
    void runningTournamentCanBeEditedButNotMovedIntoThePast() throws Exception {
        long id = createTournament("T20");
        var saved = tournaments.findById(id).orElseThrow();
        LocalDate started = LocalDate.now().minusDays(3);
        saved.setStartDate(started);
        tournaments.save(saved);

        String body = """
                {"name":"Renamed %d","location":"Pune","format":"T20",
                 "startDate":"%s","endDate":"%s"}""";
        LocalDate end = LocalDate.now().plusDays(20);
        send(put("/api/tournaments/" + id), body.formatted(id, started, end))
                .andExpect(status().isOk());
        send(put("/api/tournaments/" + id), body.formatted(id, started.minusDays(1), end))
                .andExpect(status().isBadRequest());
        send(post("/api/tournaments"), body.formatted(id + 1000, started, end))
                .andExpect(status().isBadRequest());
    }

    // ---------- replacing a bowler ----------

    @Test
    void bowlerCanBeReplacedDuringAnOver() throws Exception {
        long tid = createTournament("CUSTOM");
        long a = createTeam(tid, "RepA");
        long b = createTeam(tid, "RepB");
        List<Long> pa = createPlayers(a, "ra");
        List<Long> pb = createPlayers(b, "rb");
        long match = createMatchWithRules(tid, a, b, 5, "\"maxOversPerBowler\":1");
        long inn = startInnings(match, 1, a, b, pa.get(0), pa.get(1));
        String base = "/api/innings/" + inn;
        long first = pb.get(0), second = pb.get(1), third = pb.get(2);

        selectBowler(inn, first);
        ball(inn, pa.get(0), pa.get(1), first, ",\"batRuns\":0").andExpect(status().is2xxSuccessful());

        send(get(base + "/replacement-bowlers"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.playerId==" + first + ")]", hasSize(0)))
                .andExpect(jsonPath("$[?(@.playerId==" + second + ")]", hasSize(1)));
        send(post(base + "/bowler/replacement"), "{\"bowlerId\":" + first + "}")
                .andExpect(status().isBadRequest());
        send(post(base + "/bowler/replacement"), "{\"bowlerId\":" + pb.get(10) + "}")
                .andExpect(status().isBadRequest());           // a batter
        send(post(base + "/bowler/replacement"), "{\"bowlerId\":" + second + "}")
                .andExpect(status().isOk());

        for (int i = 0; i < 5; i++) {
            ball(inn, pa.get(0), pa.get(1), second, ",\"batRuns\":0").andExpect(status().is2xxSuccessful());
        }

        // the over is finished: neither of the two may bowl the next, and a new over cannot be "replaced"
        send(get(base + "/eligible-bowlers"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.playerId==" + first + ")]", hasSize(0)))
                .andExpect(jsonPath("$[?(@.playerId==" + second + ")]", hasSize(0)));
        send(post(base + "/bowler/replacement"), "{\"bowlerId\":" + third + "}")
                .andExpect(status().isConflict());
        send(put(base + "/bowler"), "{\"bowlerId\":" + second + "}").andExpect(status().isBadRequest());

        // with a one-over limit, the single ball used up the first bowler's quota
        selectBowler(inn, third);
        for (int i = 0; i < 6; i++) {
            ball(inn, pa.get(1), pa.get(0), third, ",\"batRuns\":0").andExpect(status().is2xxSuccessful());
        }
        send(put(base + "/bowler"), "{\"bowlerId\":" + first + "}").andExpect(status().isBadRequest());
    }

    @Test
    void battersAndKeepersBowlOnlyWhenMarked() throws Exception {
        long tid = createTournament("T20");
        long a = createTeam(tid, "CbA");
        long b = createTeam(tid, "CbB");
        List<Long> pa = createPlayers(a, "ca");
        List<Long> pb = createPlayers(b, "cb");
        long batter = pb.get(10);
        long inn = startInnings(createMatch(tid, a, b, "T20", 2), 1, a, b, pa.get(0), pa.get(1));

        send(get("/api/innings/" + inn + "/eligible-bowlers"), null)
                .andExpect(jsonPath("$[?(@.playerId==" + batter + ")]", hasSize(0)));
        send(put("/api/innings/" + inn + "/bowler"), "{\"bowlerId\":" + batter + "}")
                .andExpect(status().isBadRequest());

        for (String role : List.of("BATTER", "WICKET_KEEPER")) {
            long id = id(send(post("/api/teams/" + a + "/players"), """
                    {"name":"Part %s","role":"%s","battingStyle":"RIGHT_HAND"}""".formatted(role, role))
                    .andExpect(jsonPath("$.canBowl").value(false)));
            send(put("/api/players/" + id), """
                    {"name":"Part %s","role":"%s","battingStyle":"RIGHT_HAND","canBowl":true}"""
                    .formatted(role, role)).andExpect(jsonPath("$.canBowl").value(true));
        }

        send(put("/api/players/" + batter), """
                {"name":"Part timer","role":"BATTER","battingStyle":"RIGHT_HAND","canBowl":true}""")
                .andExpect(status().isOk());
        send(get("/api/innings/" + inn + "/eligible-bowlers"), null)
                .andExpect(jsonPath("$[?(@.playerId==" + batter + ")]", hasSize(1)));
        selectBowler(inn, batter);
    }

    // ---------- choosing playoff teams ----------

    @Test
    void playoffPairsCanBeChosenByTheAdmin() throws Exception {
        long tid = createTournament("T20");
        send(put("/api/tournaments/" + tid), """
                {"name":"Knockout %d","location":"Pune","format":"T20","playoffsEnabled":true,
                 "startDate":"%s","endDate":"%s"}""".formatted(SEQ.incrementAndGet(),
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(20))).andExpect(status().isOk());
        List<Long> teams = new ArrayList<>();
        for (String name : List.of("K1", "K2", "K3", "K4")) {
            teams.add(createTeam(tid, name));
        }
        long league = createMatch(tid, teams.get(0), teams.get(1), "T20", 2);
        send(post("/api/matches/" + league + "/cancel"), cancelBody("Rain")).andExpect(status().isOk());

        String url = "/api/tournaments/" + tid + "/playoffs";
        String body = """
                {"matchDateTime":"%s","venue":"Oval",
                 "pairings":[{"team1Id":%d,"team2Id":%d},{"team1Id":%d,"team2Id":%d}]}""";
        String when = LocalDate.now().plusDays(5) + "T10:00:00";

        send(post(url), body.formatted(when, teams.get(0), teams.get(1), teams.get(1), teams.get(2)))
                .andExpect(status().isBadRequest());           // a team twice
        send(post(url), body.formatted(when, teams.get(0), teams.get(1), teams.get(2), 999999L))
                .andExpect(status().isBadRequest());           // not in the tournament
        send(post(url), body.formatted(when, teams.get(0), teams.get(1), teams.get(2), teams.get(3)))
                .andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].team1Id").value(teams.get(0).intValue()))
                .andExpect(jsonPath("$[0].team2Id").value(teams.get(1).intValue()))
                .andExpect(jsonPath("$[1].stage").value("SEMI_FINAL"));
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
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Cricket Tournament Management API"));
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
                .andExpect(status().isOk()); // no incoming batter yet: the next batter is chosen afterwards
        mvc.perform(delete("/api/innings/" + in1 + "/deliveries/last").header("Authorization", adminAuth()))
                .andExpect(status().isOk());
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
        send(post("/api/matches/" + match + "/cancel"), cancelBody("Rain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.resultSummary").value("Match cancelled: Rain"))
                .andExpect(jsonPath("$.cancelReason").value("Rain"))
                .andExpect(jsonPath("$.winnerTeamId").doesNotExist());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/teams/" + ta))
                .andExpect(jsonPath("$.matchesPlayed").value(1))
                .andExpect(jsonPath("$.noResults").value(1))
                .andExpect(jsonPath("$.points").value(1))
                .andExpect(jsonPath("$.matchesWon").value(0));

        // nothing further can happen on a cancelled match
        send(post("/api/matches/" + match + "/cancel"), cancelBody("Rain")).andExpect(status().isConflict());
        send(post("/api/matches/" + match + "/innings"), """
                {"inningsNumber":2,"battingTeamId":%d,"bowlingTeamId":%d,
                 "strikerId":%d,"nonStrikerId":%d}""".formatted(tb, ta, b.get(5), b.get(6)))
                .andExpect(status().isConflict());
        ball(in1, a.get(5), a.get(6), b.get(1), "").andExpect(status().isConflict());

        // a scheduled match can be cancelled too, but always with a reason
        long m2 = createMatch(tid, ta, tb, "CUSTOM", 5);
        send(post("/api/matches/" + m2 + "/cancel"), cancelBody("")).andExpect(status().isBadRequest());
        send(post("/api/matches/" + m2 + "/cancel"), cancelBody("Washed out")).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultSummary").value("Match cancelled: Washed out"));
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
        send(post("/api/matches/" + match + "/cancel"), cancelBody("Rain")).andExpect(status().isOk());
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
    void adminEndpointsAreNotPublicAndTokensCanBeRefreshedAndRevoked() throws Exception {
        // admin area is closed to anonymous callers and scorers, even for GET
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/audit-logs")).andExpect(status().isUnauthorized());

        String user = "tok" + SEQ.incrementAndGet();
        send(post("/api/admin/users"), "{\"username\":\"" + user
                + "\",\"password\":\"password123\",\"role\":\"SCORER\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVE"));
        String login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(login, "$.accessToken");
        String refresh = JsonPath.read(login, "$.refreshToken");
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + access))
                .andExpect(status().isForbidden());

        // a refresh token is not accepted as an access token and vice versa
        mvc.perform(post("/api/tournaments").header("Authorization", "Bearer " + refresh)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + access + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").exists());

        // logout invalidates every existing token
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + access))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isUnauthorized());

        // change password issues new tokens and revokes the old ones
        String l2 = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"password123\"}"))
                .andReturn().getResponse().getContentAsString();
        String a2 = JsonPath.read(l2, "$.accessToken");
        mvc.perform(post("/api/auth/change-password").header("Authorization", "Bearer " + a2)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"wrong-password\",\"newPassword\":\"newpassword1\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/change-password").header("Authorization", "Bearer " + a2)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"password123\",\"newPassword\":\"newpassword1\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + a2))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"newpassword1\"}"))
                .andExpect(status().isOk());

        // disabling a user takes effect immediately
        long id = num(JsonPath.read(mvc.perform(get("/api/admin/users")
                .header("Authorization", adminAuth())).andReturn().getResponse().getContentAsString(),
                "$[?(@.username=='" + user + "')].id"));
        send(patch("/api/admin/users/" + id), "{\"status\":\"DISABLED\"}").andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"newpassword1\"}"))
                .andExpect(status().isForbidden());

        // the last active admin cannot be removed
        long adminId = num(JsonPath.read(mvc.perform(get("/api/admin/users")
                .header("Authorization", adminAuth())).andReturn().getResponse().getContentAsString(),
                "$[?(@.username=='testadmin')].id"));
        send(patch("/api/admin/users/" + adminId), "{\"status\":\"DISABLED\"}").andExpect(status().isConflict());
        mvc.perform(delete("/api/admin/users/" + adminId).header("Authorization", adminAuth()))
                .andExpect(status().isConflict());

        // writes are recorded in the audit log
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", adminAuth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].method").exists());
    }

    @Test
    void repeatedFailedLoginsAreThrottled() throws Exception {
        String user = "brute" + SEQ.incrementAndGet();
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"username\":\"" + user + "\",\"password\":\"wrong-password\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void teamPlayerAndMatchCanBeEditedAndDeletedWithinRules() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Rho");
        long tb = createTeam(tid, "Sigma");
        List<Long> a = createPlayers(ta, "R");
        List<Long> b = createPlayers(tb, "S");

        // team edit: unique name within the tournament
        send(put("/api/teams/" + ta), "{\"name\":\"Rho Royals\",\"shortName\":\"rr\",\"homeCity\":\"Pune\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Rho Royals"))
                .andExpect(jsonPath("$.shortName").value("RR"));
        send(put("/api/teams/" + ta), "{\"name\":\"sigma\",\"shortName\":\"rr\",\"homeCity\":\"Pune\"}")
                .andExpect(status().isConflict());
        send(put("/api/teams/" + ta), "{\"name\":\"\",\"shortName\":\"rr\",\"homeCity\":\"Pune\"}")
                .andExpect(status().isBadRequest());
        send(put("/api/teams/999999"), "{\"name\":\"x\",\"shortName\":\"x\",\"homeCity\":\"x\"}")
                .andExpect(status().isNotFound());

        // player edit and delete
        send(put("/api/players/" + a.get(10)), "{\"name\":\"Renamed\",\"role\":\"Wicket Keeper\",\"battingStyle\":\"LEFT_HAND\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.role").value("WICKET_KEEPER"));
        send(put("/api/players/" + a.get(10)), "{\"name\":\"X\",\"role\":\"Cook\",\"battingStyle\":\"LEFT_HAND\"}")
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/players/" + a.get(10)).header("Authorization", adminAuth()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/players/" + a.get(10))).andExpect(status().isNotFound());

        // match edit only while scheduled
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        String body = """
                {"matchName":"Edited","format":"CUSTOM","venue":"New Ground",
                 "matchDateTime":"%s","team1Id":%d,"team2Id":%d,"scheduledOvers":4}"""
                .formatted(java.time.LocalDateTime.now().plusDays(3), tb, ta);
        send(put("/api/matches/" + match), body).andExpect(status().isOk())
                .andExpect(jsonPath("$.matchName").value("Edited"))
                .andExpect(jsonPath("$.scheduledOvers").value(4))
                .andExpect(jsonPath("$.team1Id").value(tb));
        send(put("/api/matches/" + match), body.replace("\"scheduledOvers\":4", "\"scheduledOvers\":0"))
                .andExpect(status().isBadRequest());

        // a team with matches cannot be deleted; players who played cannot be deleted
        mvc.perform(delete("/api/teams/" + ta).header("Authorization", adminAuth()))
                .andExpect(status().isConflict());
        List<Long> a2 = createPlayers(ta, "R2");
        long in1 = startInnings(match, 1, tb, ta, b.get(5), b.get(6));
        send(put("/api/matches/" + match), body).andExpect(status().isConflict());
        mvc.perform(delete("/api/matches/" + match).header("Authorization", adminAuth()))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/players/" + b.get(5)).header("Authorization", adminAuth()))
                .andExpect(status().isConflict());
        send(post("/api/matches/" + match + "/cancel"), cancelBody("Rain")).andExpect(status().isOk());
        mvc.perform(delete("/api/matches/" + match).header("Authorization", adminAuth()))
                .andExpect(status().isConflict()); // it was played before being cancelled

        // an unplayed match and an empty team can be deleted
        long m2 = createMatch(tid, ta, tb, "CUSTOM", 5);
        mvc.perform(delete("/api/matches/" + m2).header("Authorization", adminAuth()))
                .andExpect(status().isNoContent());
        long lone = createTeam(tid, "Lone");
        createPlayers(lone, "LN");
        mvc.perform(delete("/api/teams/" + lone).header("Authorization", adminAuth()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/teams/" + lone)).andExpect(status().isNotFound());
    }

    @Test
    void listEndpointsSupportOptionalPagination() throws Exception {
        long tid = createTournament("T20");
        for (int i = 0; i < 5; i++) {
            createTeam(tid, "Pg" + i);
        }
        // no params: everything, with a total header
        mvc.perform(get("/api/tournaments/" + tid + "/teams"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(5)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("X-Total-Count", "5"));
        mvc.perform(get("/api/tournaments/" + tid + "/teams?page=1&size=2"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("X-Total-Count", "5"));
        mvc.perform(get("/api/tournaments/" + tid + "/teams?page=2&size=2"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/tournaments/" + tid + "/teams?page=9&size=2"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void freeHitAndWideNoBallDismissalRules() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Tau");
        long tb = createTeam(tid, "Upsilon");
        List<Long> a = createPlayers(ta, "TU");
        List<Long> b = createPlayers(tb, "UP");
        long match = createMatch(tid, ta, tb, "CUSTOM", 5);
        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        long s = a.get(5), n = a.get(6), f = b.get(2);
        String bowled = ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":" + s
                + ",\"incomingBatterId\":" + a.get(7);

        // wide: only run out / stumped / hit wicket are possible
        ball(in1, s, n, b.get(0), ",\"wideRuns\":1" + bowled).andExpect(status().isBadRequest());
        ball(in1, s, n, b.get(0), ",\"wideRuns\":1,\"wicket\":true,\"dismissalType\":\"CAUGHT\",\"dismissedPlayerId\":"
                + s + ",\"fielderId\":" + f + ",\"incomingBatterId\":" + a.get(7)).andExpect(status().isBadRequest());
        // no-ball: only run out / obstructing / hit the ball twice
        ball(in1, s, n, b.get(0), ",\"noBallRuns\":1" + bowled).andExpect(status().isBadRequest());
        // bowled can only dismiss the striker, never the non-striker
        ball(in1, s, n, b.get(0), ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":" + n
                + ",\"incomingBatterId\":" + a.get(7)).andExpect(status().isBadRequest());

        // stumped off a wide is a valid wicket (wide is not a legal ball)
        ball(in1, s, n, b.get(0), ",\"wideRuns\":1,\"wicket\":true,\"dismissalType\":\"STUMPED\",\"dismissedPlayerId\":"
                + s + ",\"fielderId\":" + f + ",\"incomingBatterId\":" + a.get(7)).andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.wickets").value(1)).andExpect(jsonPath("$.legalBalls").value(0))
                .andExpect(jsonPath("$.strikerId").value(a.get(7))).andExpect(jsonPath("$.freeHit").value(false));
        s = a.get(7);

        // a no-ball gives a free hit that survives a wide
        ball(in1, s, n, b.get(0), ",\"noBallRuns\":1").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1)).andExpect(jsonPath("$.freeHit").value(true));
        ball(in1, s, n, b.get(0), ",\"wideRuns\":1").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1)).andExpect(jsonPath("$.freeHit").value(true));
        // on the free hit, bowled is rejected but run out is allowed
        ball(in1, s, n, b.get(0), ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":" + s
                + ",\"incomingBatterId\":" + a.get(8)).andExpect(status().isBadRequest());
        ball(in1, s, n, b.get(0), ",\"batRuns\":0,\"wicket\":true,\"dismissalType\":\"RUN_OUT\",\"dismissedPlayerId\":" + n
                + ",\"fielderId\":" + f + ",\"incomingBatterId\":" + a.get(8)
                + ",\"runOutEnd\":\"NON_STRIKER_END\",\"battersCrossed\":false").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in1))
                .andExpect(jsonPath("$.freeHit").value(false)).andExpect(jsonPath("$.wickets").value(2));
        // the run-out non-striker (a6) is shown as out on the scorecard
        mvc.perform(get("/api/innings/" + in1 + "/scorecard/batting"))
                .andExpect(jsonPath("$[?(@.batterId==" + n + ")].out").value(org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.batterId==" + n + ")].dismissalType")
                        .value(org.hamcrest.Matchers.contains("RUN_OUT")));
    }

    @Test
    void retirementsAndUndoRestoreTheInningsExactly() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Phi");
        long tb = createTeam(tid, "Chi");
        List<Long> a = createPlayers(ta, "PH");
        List<Long> b = createPlayers(tb, "CH");
        long match = createMatch(tid, ta, tb, "CUSTOM", 1);
        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        String base = "/api/matches/" + match + "/innings/" + in1;

        // nothing to undo yet
        mvc.perform(delete("/api/innings/" + in1 + "/deliveries/last").header("Authorization", adminAuth()))
                .andExpect(status().isConflict());

        // a single, then a wicket (bowled) - then undo both
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":1").andExpect(status().isOk());
        ball(in1, a.get(6), a.get(5), b.get(0), ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":"
                + a.get(6) + ",\"incomingBatterId\":" + a.get(7)).andExpect(status().isOk());
        mvc.perform(get(base)).andExpect(jsonPath("$.wickets").value(1)).andExpect(jsonPath("$.totalRuns").value(1));
        mvc.perform(delete("/api/innings/" + in1 + "/deliveries/last").header("Authorization", adminAuth()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.wicket").value(true));
        mvc.perform(get(base)).andExpect(jsonPath("$.wickets").value(0)).andExpect(jsonPath("$.legalBalls").value(1))
                .andExpect(jsonPath("$.strikerId").value(a.get(6))).andExpect(jsonPath("$.nonStrikerId").value(a.get(5)));

        // retired hurt: replaced at the same end, not a wicket, may return later
        send(post("/api/innings/" + in1 + "/retire"), "{\"batterId\":" + a.get(6) + ",\"type\":\"RETIRED_HURT\",\"incomingBatterId\":" + a.get(7) + "}")
                .andExpect(status().isOk());
        mvc.perform(get(base)).andExpect(jsonPath("$.wickets").value(0))
                .andExpect(jsonPath("$.strikerId").value(a.get(7))).andExpect(jsonPath("$.legalBalls").value(1));
        mvc.perform(get("/api/innings/" + in1 + "/scorecard/batting")).andExpect(status().isOk());
        send(post("/api/innings/" + in1 + "/retire"), "{\"batterId\":999999,\"type\":\"RETIRED_HURT\",\"incomingBatterId\":" + a.get(8) + "}")
                .andExpect(status().is4xxClientError());
        // the retired batter returns when a batter retires out
        send(post("/api/innings/" + in1 + "/retire"), "{\"batterId\":" + a.get(5) + ",\"type\":\"RETIRED_OUT\",\"incomingBatterId\":" + a.get(6) + "}")
                .andExpect(status().isOk());
        mvc.perform(get(base)).andExpect(jsonPath("$.wickets").value(1)).andExpect(jsonPath("$.nonStrikerId").value(a.get(6)));
        // a retired-out batter cannot come back
        send(post("/api/innings/" + in1 + "/retire"), "{\"batterId\":" + a.get(7) + ",\"type\":\"RETIRED_HURT\",\"incomingBatterId\":" + a.get(5) + "}")
                .andExpect(status().isBadRequest());
        // undo the two retirements: crease and wickets are restored
        mvc.perform(delete("/api/innings/" + in1 + "/deliveries/last").header("Authorization", adminAuth())).andExpect(status().isOk());
        mvc.perform(delete("/api/innings/" + in1 + "/deliveries/last").header("Authorization", adminAuth())).andExpect(status().isOk());
        mvc.perform(get(base)).andExpect(jsonPath("$.wickets").value(0))
                .andExpect(jsonPath("$.strikerId").value(a.get(6))).andExpect(jsonPath("$.nonStrikerId").value(a.get(5)));

        // finish the one-over innings and the match, then undo the winning ball
        for (int i = 0; i < 5; i++) {
            ball(in1, a.get(6), a.get(5), b.get(0), ",\"batRuns\":0").andExpect(status().isOk());
        }
        mvc.perform(get(base)).andExpect(jsonPath("$.status").value("COMPLETED"));
        long in2 = startInnings(match, 2, tb, ta, b.get(5), b.get(6));
        selectBowler(in2, a.get(0));
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(tb));
        mvc.perform(get("/api/teams/" + tb)).andExpect(jsonPath("$.matchesWon").value(1)).andExpect(jsonPath("$.points").value(2));

        mvc.perform(delete("/api/innings/" + in2 + "/deliveries/last").header("Authorization", adminAuth()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("LIVE"))
                .andExpect(jsonPath("$.winnerTeamId").doesNotExist());
        mvc.perform(get("/api/matches/" + match + "/innings/" + in2))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS")).andExpect(jsonPath("$.totalRuns").value(0))
                .andExpect(jsonPath("$.legalBalls").value(0));
        mvc.perform(get("/api/teams/" + tb)).andExpect(jsonPath("$.matchesWon").value(0))
                .andExpect(jsonPath("$.matchesPlayed").value(0)).andExpect(jsonPath("$.points").value(0));
        // the first innings can no longer be corrected once the second exists
        mvc.perform(delete("/api/innings/" + in1 + "/deliveries/last").header("Authorization", adminAuth()))
                .andExpect(status().isConflict());
        // the corrected ball ends the match properly again
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":4").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(tb));
    }

    private long addPlayer(long teamId, String name, String role) throws Exception {
        return id(send(post("/api/teams/" + teamId + "/players"),
                "{\"name\":\"" + name + "\",\"role\":\"" + role
                        + "\",\"battingStyle\":\"RIGHT_HAND\",\"bowlingStyle\":\"RIGHT_ARM_FAST\"}")
                .andExpect(status().isCreated()));
    }

    private String xiJson(List<Long> t1, List<Long> t2) {
        return "{\"team1PlayerIds\":" + t1 + ",\"team2PlayerIds\":" + t2 + "}";
    }

    @Test
    void tossPlayingXiSubstitutionsAndPlayerOfTheMatch() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Psi");
        long tb = createTeam(tid, "Omega");
        List<Long> a = createPlayers(ta, "PS");
        List<Long> b = createPlayers(tb, "OM");
        long aSub = addPlayer(ta, "PSsub", "BATTER");
        long bSubBowler = addPlayer(tb, "OMsub", "BOWLER");
        long bSubBat = addPlayer(tb, "OMsub2", "BATTER");
        long match = createMatch(tid, ta, tb, "CUSTOM", 1);

        // toss: winner must be one of the two teams; the decision drives innings 1
        long other = createTeam(tid, "Outsider");
        send(post("/api/matches/" + match + "/toss"), "{\"winnerTeamId\":" + other + ",\"decision\":\"BAT\"}")
                .andExpect(status().isBadRequest());
        send(post("/api/matches/" + match + "/toss"), "{\"winnerTeamId\":" + ta + ",\"decision\":\"FLY\"}")
                .andExpect(status().isBadRequest());
        send(post("/api/matches/" + match + "/toss"), "{\"winnerTeamId\":" + ta + ",\"decision\":\"BOWL\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.tossWinnerTeamId").value(ta))
                .andExpect(jsonPath("$.tossDecision").value("BOWL"));

        // playing XI: exactly 11 distinct players of the right team
        List<Long> xiA = a;                      // the 11 regular players
        List<Long> xiB = new ArrayList<>(b);
        send(put("/api/matches/" + match + "/playing-xi"), xiJson(xiA.subList(0, 10), xiB))
                .andExpect(status().isBadRequest());
        List<Long> wrong = new ArrayList<>(xiA);
        wrong.set(0, b.get(0));
        send(put("/api/matches/" + match + "/playing-xi"), xiJson(wrong, xiB)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches/" + match + "/playing-xi")).andExpect(jsonPath("$.defined").value(false));
        send(put("/api/matches/" + match + "/playing-xi"), xiJson(xiA, xiB))
                .andExpect(status().isOk()).andExpect(jsonPath("$.defined").value(true))
                .andExpect(jsonPath("$.team1", hasSize(11))).andExpect(jsonPath("$.team2", hasSize(11)));

        // toss said team A bowls, so team B must bat first
        startInningsExpect(match, 1, ta, tb, a.get(5), a.get(6), 400);
        // openers must be in the XI
        startInningsExpect(match, 1, tb, ta, bSubBat, b.get(6), 400);
        long in1 = startInnings(match, 1, tb, ta, b.get(5), b.get(6));
        // the toss and the XI are locked once play starts
        send(post("/api/matches/" + match + "/toss"), "{\"winnerTeamId\":" + ta + ",\"decision\":\"BAT\"}")
                .andExpect(status().isConflict());
        send(put("/api/matches/" + match + "/playing-xi"), xiJson(xiA, xiB)).andExpect(status().isConflict());

        // bowlers must be in the XI too: the substitute bowler is not offered
        long aSubBowler = addPlayer(ta, "PSsubBowler", "BOWLER");
        mvc.perform(get("/api/innings/" + in1 + "/eligible-bowlers"))
                .andExpect(jsonPath("$[?(@.playerId==" + aSubBowler + ")]", hasSize(0)));
        send(put("/api/innings/" + in1 + "/bowler"), "{\"bowlerId\":" + aSubBowler + "}")
                .andExpect(status().isBadRequest());
        selectBowler(in1, a.get(0));

        // substitutions: reason, XI membership and "currently busy" rules
        String sub = "{\"teamId\":" + ta + ",\"outPlayerId\":%d,\"inPlayerId\":%d,\"reason\":\"%s\"}";
        send(post("/api/matches/" + match + "/substitutions"), sub.formatted(a.get(0), aSubBowler, "TEA"))
                .andExpect(status().isBadRequest());
        send(post("/api/matches/" + match + "/substitutions"), sub.formatted(a.get(0), aSubBowler, "INJURY"))
                .andExpect(status().isConflict());          // a0 is bowling right now
        send(post("/api/matches/" + match + "/substitutions"), sub.formatted(a.get(1), aSubBowler, "CONCUSSION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.team1[?(@.playerId==" + aSubBowler + ")].playing").value(org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$.team1[?(@.playerId==" + a.get(1) + ")].playing").value(org.hamcrest.Matchers.contains(false)));
        // a replaced player cannot come back, and a new player can only come in once
        send(post("/api/matches/" + match + "/substitutions"), sub.formatted(a.get(2), a.get(1), "INJURY"))
                .andExpect(status().isBadRequest());
        send(post("/api/matches/" + match + "/substitutions"), sub.formatted(a.get(1), aSub, "INJURY"))
                .andExpect(status().isBadRequest());

        // finish the match: B scores 5, A chases 6 and wins; A's substitute can bowl later
        penaltyThenDots(in1, b.get(5), b.get(6), a.get(0), 5);
        // a0 has bowled, so even though the innings is over a0 cannot be replaced any more
        send(post("/api/matches/" + match + "/substitutions"), sub.formatted(a.get(0), aSub, "INJURY"))
                .andExpect(status().isConflict());
        long in2 = startInnings(match, 2, ta, tb, a.get(5), a.get(6));
        selectBowler(in2, b.get(0));
        ball(in2, a.get(5), a.get(6), b.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(ta));

        // player of the match: only after completion, from one of the two teams
        send(put("/api/matches/" + match + "/player-of-the-match"), "{\"playerId\":" + other + "}")
                .andExpect(status().is4xxClientError());
        send(put("/api/matches/" + match + "/player-of-the-match"), "{\"playerId\":" + a.get(5) + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.playerOfTheMatchId").value(a.get(5)))
                .andExpect(jsonPath("$.resultLocked").value(true));
        // saving the player of the match closes the result: the last ball can no longer be undone
        mvc.perform(delete("/api/innings/" + in2 + "/deliveries/last").header("Authorization", adminAuth()))
                .andExpect(status().isConflict());
        long m2 = createMatch(tid, ta, tb, "CUSTOM", 1);
        send(put("/api/matches/" + m2 + "/player-of-the-match"), "{\"playerId\":" + a.get(5) + "}")
                .andExpect(status().isConflict());
    }

    @Test
    void scorerCommentsGoLiveBetweenBalls() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Cm1");
        long tb = createTeam(tid, "Cm2");
        List<Long> a = createPlayers(ta, "CA");
        List<Long> b = createPlayers(tb, "CB");
        long match = createMatch(tid, ta, tb, "CUSTOM", 1);
        String url = "/api/matches/" + match + "/comments";

        // only while the match is live
        send(post(url), "{\"text\":\"Welcome\"}").andExpect(status().isConflict());

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));

        send(post(url), "{\"text\":\"   \"}").andExpect(status().isBadRequest());
        send(post(url), "{\"text\":\"Play   starts\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("Play starts"))
                .andExpect(jsonPath("$.afterDeliveryNumber").value(0));

        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":1").andExpect(status().isOk());
        send(post(url), "{\"text\":\"Drinks break\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.afterDeliveryNumber").value(1))
                .andExpect(jsonPath("$.inningsId").value(in1));

        // public, oldest first
        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].text").value("Play starts"))
                .andExpect(jsonPath("$[1].text").value("Drinks break"));
    }

    @Test
    void closingAFinishedMatchLocksItsResult() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Lk1");
        long tb = createTeam(tid, "Lk2");
        List<Long> p1 = createPlayers(ta, "LA");
        List<Long> p2 = createPlayers(tb, "LB");
        long m = createMatch(tid, ta, tb, "CUSTOM", 1);

        // a match that is not finished cannot be closed
        send(post("/api/matches/" + m + "/finalise"), null).andExpect(status().isConflict());

        long i1 = startInnings(m, 1, ta, tb, p1.get(5), p1.get(6));
        selectBowler(i1, p2.get(0));
        penaltyThenDots(i1, p1.get(5), p1.get(6), p2.get(0), 5);
        long i2 = startInnings(m, 2, tb, ta, p2.get(5), p2.get(6));
        selectBowler(i2, p1.get(0));
        ball(i2, p2.get(5), p2.get(6), p1.get(0), ",\"batRuns\":6").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + m)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.resultLocked").value(false));

        // a finished match still takes a closing note until it is closed
        send(post("/api/matches/" + m + "/comments"), "{\"text\":\"Man of the series: Sam\"}").andExpect(status().isOk());

        // closing it (no player of the match chosen) locks the result; closing twice is harmless
        send(post("/api/matches/" + m + "/finalise"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultLocked").value(true))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        send(post("/api/matches/" + m + "/finalise"), null).andExpect(status().isOk());

        // once closed, no more comments
        send(post("/api/matches/" + m + "/comments"), "{\"text\":\"Too late\"}").andExpect(status().isConflict());

        // nothing can be undone any more, and the match stays completed
        mvc.perform(delete("/api/innings/" + i2 + "/deliveries/last").header("Authorization", adminAuth()))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/matches/" + m)).andExpect(jsonPath("$.status").value("COMPLETED"));

        // the player of the match can still be saved afterwards
        send(put("/api/matches/" + m + "/player-of-the-match"), "{\"playerId\":" + p1.get(5) + "}").andExpect(status().isOk());
    }

    /** Plays a one-over match where the side batting second chases 6 and wins. */
    private void quickChaseWin(long matchId, long batFirst, long bowlFirst,
            List<Long> p1, List<Long> p2) throws Exception {
        long i1 = startInnings(matchId, 1, batFirst, bowlFirst, p1.get(5), p1.get(6));
        selectBowler(i1, p2.get(0));
        penaltyThenDots(i1, p1.get(5), p1.get(6), p2.get(0), 5);
        long i2 = startInnings(matchId, 2, bowlFirst, batFirst, p2.get(5), p2.get(6));
        selectBowler(i2, p1.get(0));
        ball(i2, p2.get(5), p2.get(6), p1.get(0), ",\"batRuns\":6").andExpect(status().isOk());
    }

    @Test
    void roundRobinFixturesPlayoffsAndChampion() throws Exception {
        String body = """
                {"name":"League %d","location":"Pune","format":"CUSTOM","playoffsEnabled":true,
                 "startDate":"%s","endDate":"%s"}""".formatted(SEQ.incrementAndGet(),
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(10));
        long tid = id(send(post("/api/tournaments"), body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.playoffsEnabled").value(true)));

        // fixtures need two teams
        String rr = "{\"startDate\":\"" + LocalDate.now().plusDays(1)
                + "\",\"venue\":\"Main Ground\",\"scheduledOvers\":1,\"matchesPerDay\":3}";
        send(post("/api/tournaments/" + tid + "/fixtures/round-robin"), rr).andExpect(status().isConflict());

        long[] t = new long[4];
        List<List<Long>> players = new ArrayList<>();
        String[] names = {"Fa", "Fb", "Fc", "Fd"};
        for (int i = 0; i < 4; i++) {
            t[i] = createTeam(tid, names[i]);
            players.add(createPlayers(t[i], names[i] + "_"));
        }

        // playoffs cannot start before any league match exists
        String po = "{\"matchDateTime\":\"" + java.time.LocalDateTime.now().plusDays(8)
                + "\",\"venue\":\"Final Ground\",\"scheduledOvers\":1}";
        send(post("/api/tournaments/" + tid + "/playoffs"), po).andExpect(status().isConflict());

        // 4 teams -> 6 matches, every pair exactly once, 3 per day over 2 days
        String res = send(post("/api/tournaments/" + tid + "/fixtures/round-robin"), rr)
                .andExpect(status().isCreated()).andExpect(jsonPath("$", hasSize(6)))
                .andReturn().getResponse().getContentAsString();
        java.util.Set<String> pairs = new java.util.HashSet<>();
        for (int i = 0; i < 6; i++) {
            long a = ((Number) JsonPath.read(res, "$[" + i + "].team1Id")).longValue();
            long b = ((Number) JsonPath.read(res, "$[" + i + "].team2Id")).longValue();
            pairs.add(Math.min(a, b) + "-" + Math.max(a, b));
            org.junit.jupiter.api.Assertions.assertEquals("LEAGUE", JsonPath.read(res, "$[" + i + "].stage"));
        }
        assertEquals(6, pairs.size());
        send(post("/api/tournaments/" + tid + "/fixtures/round-robin"), rr).andExpect(status().isConflict());
        // the league is not finished, so the playoffs cannot be drawn yet
        send(post("/api/tournaments/" + tid + "/playoffs"), po).andExpect(status().isConflict());

        // abandon the whole league (no points), then draw the semi-finals from the table
        for (int i = 0; i < 6; i++) {
            long m = ((Number) JsonPath.read(res, "$[" + i + "].id")).longValue();
            send(post("/api/matches/" + m + "/cancel"), cancelBody("Rain")).andExpect(status().isOk());
        }
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("ONGOING"));
        String semis = send(post("/api/tournaments/" + tid + "/playoffs"), po)
                .andExpect(status().isCreated()).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].stage").value("SEMI_FINAL"))
                .andExpect(jsonPath("$[0].team1Id").value(t[0])).andExpect(jsonPath("$[0].team2Id").value(t[3]))
                .andExpect(jsonPath("$[1].team1Id").value(t[1])).andExpect(jsonPath("$[1].team2Id").value(t[2]))
                .andReturn().getResponse().getContentAsString();
        long sf1 = ((Number) JsonPath.read(semis, "$[0].id")).longValue();
        long sf2 = ((Number) JsonPath.read(semis, "$[1].id")).longValue();

        // the final needs both semi-finals completed
        send(post("/api/tournaments/" + tid + "/playoffs"), po).andExpect(status().isConflict());
        quickChaseWin(sf1, t[0], t[3], players.get(0), players.get(3));   // Fd wins
        send(post("/api/tournaments/" + tid + "/playoffs"), po).andExpect(status().isConflict());
        quickChaseWin(sf2, t[1], t[2], players.get(1), players.get(2));   // Fc wins

        String fin = send(post("/api/tournaments/" + tid + "/playoffs"), po)
                .andExpect(status().isCreated()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].stage").value("FINAL"))
                .andExpect(jsonPath("$[0].team1Id").value(t[3])).andExpect(jsonPath("$[0].team2Id").value(t[2]))
                .andReturn().getResponse().getContentAsString();
        send(post("/api/tournaments/" + tid + "/playoffs"), po).andExpect(status().isConflict());
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("ONGOING"))
                .andExpect(jsonPath("$.championTeamId").doesNotExist());

        quickChaseWin(((Number) JsonPath.read(fin, "$[0].id")).longValue(), t[3], t[2], players.get(3), players.get(2));
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.championTeamId").value(t[2]))
                .andExpect(jsonPath("$.championTeamName").value("Fc"));

        // a tournament without playoffs cannot generate them, and its champion is the table leader
        long plain = createTournament("CUSTOM");
        send(post("/api/tournaments/" + plain + "/playoffs"), po).andExpect(status().isConflict());
    }

    @Test
    void leagueOnlyTournamentChampionIsTheTableLeader() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Qa");
        long tb = createTeam(tid, "Qb");
        List<Long> a = createPlayers(ta, "QA_");
        List<Long> b = createPlayers(tb, "QB_");
        // fixtures must stay inside the tournament dates
        send(post("/api/tournaments/" + tid + "/fixtures/round-robin"),
                "{\"startDate\":\"" + LocalDate.now().plusDays(1) + "\",\"venue\":\"G\",\"scheduledOvers\":1,"
                        + "\"doubleRoundRobin\":true,\"matchesPerDay\":1}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$", hasSize(2)));
        send(post("/api/tournaments/" + createTournament("CUSTOM") + "/fixtures/round-robin"),
                "{\"startDate\":\"" + LocalDate.now().plusDays(1) + "\",\"venue\":\"G\"}")
                .andExpect(status().isConflict());   // no teams
        String list = mvc.perform(get("/api/tournaments/" + tid + "/matches")).andReturn().getResponse().getContentAsString();
        long m1 = ((Number) JsonPath.read(list, "$[0].id")).longValue();
        long m2 = ((Number) JsonPath.read(list, "$[1].id")).longValue();
        long m1Team1 = ((Number) JsonPath.read(list, "$[0].team1Id")).longValue();
        long m2Team1 = ((Number) JsonPath.read(list, "$[1].team1Id")).longValue();
        // home and away are swapped in the second leg
        org.junit.jupiter.api.Assertions.assertNotEquals(m1Team1, m2Team1);
        quickChaseWin(m1, m1Team1, m1Team1 == ta ? tb : ta, m1Team1 == ta ? a : b, m1Team1 == ta ? b : a);
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("ONGOING"))
                .andExpect(jsonPath("$.championTeamId").doesNotExist());
        quickChaseWin(m2, m2Team1, m2Team1 == ta ? tb : ta, m2Team1 == ta ? a : b, m2Team1 == ta ? b : a);
        // each side won once (2 points each); a tie on points and wins goes to net run rate
        mvc.perform(get("/api/tournaments/" + tid)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.championTeamId").exists());
    }

    @Test
    void testMatchDaysSessionsAndFollowOnLeadDependOnLength() throws Exception {
        long tid = createTournament("TEST");
        long ta = createTeam(tid, "Da");
        long tb = createTeam(tid, "Db");
        List<Long> a = createPlayers(ta, "DA_");
        List<Long> b = createPlayers(tb, "DB_");
        String mm = """
                {"matchName":"T","format":"TEST","venue":"G","matchDateTime":"%s",
                 "team1Id":%d,"team2Id":%d,"scheduledDays":%s}""";
        send(post("/api/tournaments/" + tid + "/matches"),
                mm.formatted(java.time.LocalDateTime.now().plusDays(2), ta, tb, "9")).andExpect(status().isBadRequest());
        long m = id(send(post("/api/tournaments/" + tid + "/matches"),
                mm.formatted(java.time.LocalDateTime.now().plusDays(2), ta, tb, "2"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.scheduledDays").value(2)));
        // limited-overs matches have no day count
        long t20 = createTournament("T20");
        long x = createTeam(t20, "Xa");
        long y = createTeam(t20, "Xb");
        send(post("/api/tournaments/" + t20 + "/matches"), """
                {"matchName":"M","format":"T20","venue":"G","matchDateTime":"%s","team1Id":%d,"team2Id":%d,
                 "scheduledOvers":20,"scheduledDays":3}""".formatted(java.time.LocalDateTime.now().plusDays(2), x, y))
                .andExpect(status().isBadRequest());

        send(post("/api/matches/" + m + "/end-session"), null).andExpect(status().isConflict());  // not started
        long i1 = startInnings(m, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(i1, b.get(0));
        mvc.perform(get("/api/matches/" + m)).andExpect(jsonPath("$.currentDay").value(1))
                .andExpect(jsonPath("$.currentSession").value(1));
        send(post("/api/matches/" + m + "/end-session"), null).andExpect(jsonPath("$.currentSession").value(2));
        send(post("/api/matches/" + m + "/end-session"), null).andExpect(jsonPath("$.currentSession").value(3));
        send(post("/api/matches/" + m + "/end-session"), null)
                .andExpect(jsonPath("$.currentDay").value(2)).andExpect(jsonPath("$.currentSession").value(1));

        // a 2-day match needs a lead of 100 for the follow-on (not 200)
        ball(i1, a.get(5), a.get(6), b.get(0), ",\"penaltyRuns\":100").andExpect(status().isOk());
        send(post("/api/matches/" + m + "/innings/" + i1 + "/declare"), null).andExpect(status().isOk());
        long i2 = startInnings(m, 2, tb, ta, b.get(5), b.get(6));
        selectBowler(i2, a.get(0));
        send(post("/api/matches/" + m + "/innings/" + i2 + "/declare"), null).andExpect(status().isOk());
        send(post("/api/matches/" + m + "/follow-on"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.followOnEnforced").value(true));

        // running out of days draws the match
        send(post("/api/matches/" + m + "/next-day"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.resultType").value("DRAW"));
    }

    @Test
    void umpireSuppliedRevisedTargetOverridesTheScaledTarget() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Ra");
        long tb = createTeam(tid, "Rb");
        List<Long> a = createPlayers(ta, "RA_");
        List<Long> b = createPlayers(tb, "RB_");
        long match = createMatch(tid, ta, tb, "CUSTOM", 2);
        send(patch("/api/matches/" + match + "/revised-target"), "{\"target\":15}").andExpect(status().isConflict());

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        penaltyThenDots(in1, a.get(5), a.get(6), b.get(0), 20);
        selectBowler(in1, b.get(1));
        bowlOver(in1, a.get(6), a.get(5), b.get(1));

        send(patch("/api/matches/" + match + "/revised-target"), "{\"target\":0}").andExpect(status().isBadRequest());
        send(patch("/api/matches/" + match + "/revised-target"), "{\"target\":15}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.revisedTarget").value(15));
        long in2 = startInnings(match, 2, tb, ta, b.get(5), b.get(6));
        mvc.perform(get("/api/matches/" + match + "/innings/" + in2)).andExpect(jsonPath("$.target").value(15));
        send(patch("/api/matches/" + match + "/revised-target"), "{\"target\":9}").andExpect(status().isOk());
        selectBowler(in2, a.get(0));
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"penaltyRuns\":5").andExpect(status().isOk());
        send(patch("/api/matches/" + match + "/revised-target"), "{\"target\":5}").andExpect(status().isBadRequest());
        ball(in2, b.get(5), b.get(6), a.get(0), ",\"batRuns\":4").andExpect(status().isOk());
        mvc.perform(get("/api/matches/" + match)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.winnerTeamId").value(tb))
                .andExpect(jsonPath("$.resultSummary").value(containsString("revised target 9")));
    }

    @Autowired
    private com.cricket.tournament.repository.InningsRepository inningsRepository;

    @Test
    void statsFallOfWicketsAndPartnerships() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Sa");
        long tb = createTeam(tid, "Sb");
        List<Long> a = createPlayers(ta, "SA_");
        List<Long> b = createPlayers(tb, "SB_");
        long match = createMatch(tid, ta, tb, "CUSTOM", 2);
        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));
        long a5 = a.get(5), a6 = a.get(6), a7 = a.get(7), bw = b.get(0);

        ball(in1, a5, a6, bw, ",\"batRuns\":4").andExpect(status().isOk());
        ball(in1, a5, a6, bw, ",\"batRuns\":6").andExpect(status().isOk());
        ball(in1, a5, a6, bw, ",\"batRuns\":1").andExpect(status().isOk());       // single: a6 on strike
        ball(in1, a6, a5, bw, ",\"batRuns\":2").andExpect(status().isOk());
        ball(in1, a6, a5, bw, ",\"wicket\":true,\"dismissalType\":\"BOWLED\",\"dismissedPlayerId\":"
                + a6 + ",\"incomingBatterId\":" + a7).andExpect(status().isOk());
        ball(in1, a7, a5, bw, ",\"wideRuns\":1").andExpect(status().isOk());
        ball(in1, a7, a5, bw, ",\"batRuns\":0").andExpect(status().isOk());       // 6th legal ball

        // fall of wickets: 13 runs when a6 fell, after 4 legal balls + the 5th = 0.5
        mvc.perform(get("/api/innings/" + in1 + "/fall-of-wickets"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].wicket").value(1)).andExpect(jsonPath("$[0].score").value(13))
                .andExpect(jsonPath("$[0].overs").value("0.5")).andExpect(jsonPath("$[0].batterId").value(a6))
                .andExpect(jsonPath("$[0].dismissalType").value("BOWLED"));

        // partnerships: a5+a6 added 13 (11 + 2) in 5 balls; a7+a5 are unbroken with 1 extra
        mvc.perform(get("/api/innings/" + in1 + "/partnerships"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].wicket").value(1)).andExpect(jsonPath("$[0].runs").value(13))
                .andExpect(jsonPath("$[0].batter1Runs").value(11)).andExpect(jsonPath("$[0].batter2Runs").value(2))
                .andExpect(jsonPath("$[0].balls").value(5)).andExpect(jsonPath("$[0].endedBy").value("BOWLED"))
                .andExpect(jsonPath("$[1].wicket").doesNotExist()).andExpect(jsonPath("$[1].runs").value(1))
                .andExpect(jsonPath("$[1].extras").value(1)).andExpect(jsonPath("$[1].balls").value(1))
                .andExpect(jsonPath("$[1].endedBy").doesNotExist());

        // player statistics
        mvc.perform(get("/api/players/" + a5 + "/stats"))
                .andExpect(jsonPath("$.matches").value(1))
                .andExpect(jsonPath("$.batting.innings").value(1)).andExpect(jsonPath("$.batting.runs").value(11))
                .andExpect(jsonPath("$.batting.ballsFaced").value(3)).andExpect(jsonPath("$.batting.fours").value(1))
                .andExpect(jsonPath("$.batting.sixes").value(1)).andExpect(jsonPath("$.batting.highScore").value(11))
                .andExpect(jsonPath("$.batting.notOuts").value(1)).andExpect(jsonPath("$.batting.average").doesNotExist())
                .andExpect(jsonPath("$.batting.strikeRate").value(366.67));
        mvc.perform(get("/api/players/" + a6 + "/stats"))
                .andExpect(jsonPath("$.batting.runs").value(2)).andExpect(jsonPath("$.batting.notOuts").value(0))
                .andExpect(jsonPath("$.batting.average").value(2.0));
        mvc.perform(get("/api/players/" + bw + "/stats"))
                .andExpect(jsonPath("$.bowling.wickets").value(1)).andExpect(jsonPath("$.bowling.legalBalls").value(6))
                .andExpect(jsonPath("$.bowling.overs").value("1.0")).andExpect(jsonPath("$.bowling.runsConceded").value(14))
                .andExpect(jsonPath("$.bowling.economy").value(14.0)).andExpect(jsonPath("$.bowling.bestFigures").value("1/14"))
                .andExpect(jsonPath("$.bowling.average").value(14.0));
        mvc.perform(get("/api/players/999999/stats")).andExpect(status().isNotFound());

        // tournament leaderboards
        mvc.perform(get("/api/tournaments/" + tid + "/stats/top-batters?limit=2"))
                .andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0].playerId").value(a5))
                .andExpect(jsonPath("$[1].playerId").value(a6));
        mvc.perform(get("/api/tournaments/" + tid + "/stats/top-bowlers"))
                .andExpect(jsonPath("$[0].playerId").value(bw)).andExpect(jsonPath("$[0].bowling.wickets").value(1));
        mvc.perform(get("/api/tournaments/999999/stats/top-batters")).andExpect(status().isNotFound());
    }

    @Test
    void liveFeedStreamsUpdatesAndStaleSavesAreRejected() throws Exception {
        long tid = createTournament("CUSTOM");
        long ta = createTeam(tid, "Ta");
        long tb = createTeam(tid, "Tb");
        List<Long> a = createPlayers(ta, "TA_");
        List<Long> b = createPlayers(tb, "TB_");
        long match = createMatch(tid, ta, tb, "CUSTOM", 2);
        mvc.perform(get("/api/matches/999999/live")).andExpect(status().isNotFound());

        org.springframework.test.web.servlet.MvcResult stream = mvc.perform(get("/api/matches/" + match + "/live"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.request().asyncStarted())
                .andReturn();

        long in1 = startInnings(match, 1, ta, tb, a.get(5), a.get(6));
        selectBowler(in1, b.get(0));

        // a stale copy of the innings cannot overwrite a newer score (two scorers at once)
        com.cricket.tournament.entity.Innings stale = inningsRepository.findById(in1).orElseThrow();
        ball(in1, a.get(5), a.get(6), b.get(0), ",\"batRuns\":4").andExpect(status().isOk());
        stale.setTotalRuns(99);
        org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.orm.ObjectOptimisticLockingFailureException.class,
                () -> inningsRepository.save(stale));

        String events = stream.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(events.contains("event:snapshot"), events);
        org.junit.jupiter.api.Assertions.assertTrue(events.contains("event:update"), events);
        org.junit.jupiter.api.Assertions.assertTrue(events.contains("\"totalRuns\":4"), events);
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
