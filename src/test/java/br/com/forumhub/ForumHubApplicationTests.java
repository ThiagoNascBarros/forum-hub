package br.com.forumhub;

import br.com.forumhub.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

class ForumHubApplicationTests extends AbstractIntegrationTest {

	@Autowired
	private DataSource dataSource;

	@Test
	void contextLoads() {
	}

	@Test
	void datasource_pointsAtTestcontainersMysql_notLocalDatabase() throws Exception {
		String url = dataSource.getConnection().getMetaData().getURL();

		assertThat(url).contains(":" + MYSQL.getFirstMappedPort() + "/");
		assertThat(url).doesNotContain("localhost/forum_hub");
	}

}
