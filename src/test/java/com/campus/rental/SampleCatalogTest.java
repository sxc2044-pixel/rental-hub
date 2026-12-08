package com.campus.rental;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles("demo")
@AutoConfigureMockMvc
@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:catalogsamples;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
      "rental.catalog-samples=true",
      "logging.level.root=WARN"
    })
class SampleCatalogTest {
  @Autowired Store db;
  @Autowired SampleCatalog catalog;
  @Autowired MockMvc mvc;

  @Test
  void createsSequentialStudentsWithHashedPasswords() {
    assertEquals(26, db.count("SELECT COUNT(*) FROM t_user WHERE role<>'LANDLORD'"));
    for (long n = 2023100514L; n <= 2023100537L; n++) {
      var user = db.one("SELECT password_hash,role FROM t_user WHERE account=?", Long.toString(n));
      assertEquals("STUDENT", user.get("role"));
      assertTrue(
          new BCryptPasswordEncoder().matches("Student123!", user.get("password_hash").toString()));
    }
  }

  @Test
  void enrichesCatalogWithPhotosAndStoredSpecifications() {
    assertEquals(40, db.count("SELECT COUNT(*) FROM t_house"));
    assertEquals(39, db.count("SELECT COUNT(*) FROM t_house WHERE status='PUBLISHED'"));
    assertEquals(
        40,
        db.count(
            "SELECT COUNT(*) FROM t_house WHERE image LIKE '/images/home-%.jpg' AND floor_info<>''"
                + " AND transport<>'' AND available_from IS NOT NULL"));
    assertEquals(
        3, db.count("SELECT COUNT(*) FROM t_house WHERE title LIKE '华师书院%' AND region='天河区'"));
    for (var row : db.list("SELECT floor_info FROM t_house")) {
      String[] floor = row.get("floor_info").toString().replace("层", "").split("/");
      assertTrue(Integer.parseInt(floor[0]) <= Integer.parseInt(floor[1]));
    }
  }

  @Test
  void repeatedStartupDoesNotDuplicateOrOverwriteEditedRecords() throws Exception {
    db.update("UPDATE t_user SET name='保留已编辑姓名',enabled=false WHERE account='2023100514'");
    long id =
        Store.id(db.one("SELECT id FROM t_house WHERE title LIKE '暨南雅苑%' ORDER BY id LIMIT 1"));
    db.update("UPDATE t_house SET description='保留用户编辑的介绍',region='海珠区' WHERE id=?", id);
    catalog.run();
    catalog.run();
    assertEquals("海珠区", db.one("SELECT region FROM t_house WHERE id=?", id).get("region"));
    assertEquals(32, db.count("SELECT COUNT(*) FROM t_user"));
    assertEquals(40, db.count("SELECT COUNT(*) FROM t_house"));
    assertEquals(
        "保留已编辑姓名", db.one("SELECT name FROM t_user WHERE account='2023100514'").get("name"));
    assertEquals(
        "保留用户编辑的介绍", db.one("SELECT description FROM t_house WHERE id=?", id).get("description"));
  }

  @Test
  void filtersByCityAndDistrictAndShowsOnlyPublishedData() throws Exception {
    mvc.perform(get("/api/houses").param("city", "深圳"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(6))
        .andExpect(jsonPath("$.items[0].city").value("深圳"));
    mvc.perform(get("/api/houses").param("city", "广州"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(33));
    mvc.perform(get("/api/houses").param("city", "深圳").param("region", "南山区").param("maxRent", "3300"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
    mvc.perform(get("/api/houses").param("city", "深圳").param("region", "天河区"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
    mvc.perform(get("/api/houses").param("city", "上海")).andExpect(status().isBadRequest());
  }

  @Test
  void demoLandlordsOwnSeparateListingsAndCannotEditAnotherOwnersHouse() throws Exception {
    var owners = db.list("SELECT u.id AS owner_id,u.password_hash,h.id FROM t_user u JOIN t_house h"
        + " ON h.owner_id=u.id WHERE u.role='LANDLORD' AND h.city='深圳' ORDER BY u.id");
    assertEquals(6, owners.size());
    assertEquals(6, owners.stream().map(row -> row.get("owner_id")).distinct().count());
    var owner = owners.getFirst();
    var session = new MockHttpSession();
    var user = db.one("SELECT id,role,session_version,enabled FROM t_user WHERE id=?", owner.get("owner_id"));
    session.setAttribute("user", user);
    mvc.perform(get("/api/rental/houses").session(session))
        .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    mvc.perform(put("/api/rental/houses/" + Store.id(owners.getLast())).session(session)
        .header("X-CSRF-Token", WebConfig.csrf(session)).contentType("application/json").content("{}"))
        .andExpect(status().isNotFound());
    mvc.perform(put("/api/rental/houses/" + Store.id(owner)).session(session)
        .contentType("application/json").content("{}"))
        .andExpect(status().isForbidden());
    assertTrue(new BCryptPasswordEncoder().matches("Landlord123!", owner.get("password_hash").toString()));
  }
}
