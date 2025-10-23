
package com.cognicx.ivx.configuration.db;

import java.util.Properties;

import javax.sql.DataSource;

import com.cognicx.ivx.util.Encryption;
import jakarta.persistence.EntityManagerFactory;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.SessionFactory;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.hibernate5.HibernateTransactionManager;
import org.springframework.orm.hibernate5.LocalSessionFactoryBean;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.JpaVendorAdapter;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

import com.cognicx.ivx.constant.ApplicationConstant;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@Slf4j
@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(basePackages = {
        "com.ison.app.JpaRepository"}, entityManagerFactoryRef = "firstEntityManager", transactionManagerRef = "transactionManager")
public class DataSourceConfiguration {

    private static final Logger logger = LogManager.getLogger(DataSourceConfiguration.class);

    @Autowired
    private Environment environment;




    @Bean(destroyMethod = "close", name = ApplicationConstant.FIRST_DATA_SOURCE_BEAN_NAME)
    public DataSource firstDataSource() throws Exception {
        HikariConfig dataSourceConfig = new HikariConfig();

        dataSourceConfig.setDriverClassName(environment.getRequiredProperty("db1.datasource.driver-class-name"));
        dataSourceConfig.setJdbcUrl(environment.getRequiredProperty("db1.datasource.url"));
        dataSourceConfig.setUsername(environment.getRequiredProperty("db1.datasource.username"));

//        String dbPassword = environment.getRequiredProperty("db1.datasource.password");
        dataSourceConfig.setPassword(environment.getRequiredProperty("db1.datasource.password"));
        dataSourceConfig.setMaximumPoolSize(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.maximum-pool-size")));
        dataSourceConfig.setMinimumIdle(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.minimum-idle")));
        dataSourceConfig.setIdleTimeout(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.idle-timeout")));
        dataSourceConfig.setConnectionTimeout(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.connection-timeout")));
        dataSourceConfig.setLeakDetectionThreshold(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.leak-detection-threshold")));
//			dataSourceConfig.setMaximumPoolSize(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.maximum-pool-size")));
//			dataSourceConfig.setMinimumIdle(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.minimum-idle")));
//			dataSourceConfig.setIdleTimeout(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.idle-timeout")));
//			dataSourceConfig.setConnectionTimeout(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.connection-timeout")));
//			dataSourceConfig.setLeakDetectionThreshold(Integer.parseInt(environment.getRequiredProperty("spring.datasource.hikari.leak-detection-threshold")));
        logger.info("Max Connection Pool config: " + dataSourceConfig.getMaximumPoolSize());
        logger.debug("Max Connection Pool config: " + dataSourceConfig.getMaximumPoolSize());
        return new HikariDataSource(dataSourceConfig);
    }

//	public String getConnectionPoolMetrics() {
//		int totalConnections = hikariDataSource.getHikariPoolMXBean().getTotalConnections();
//		int activeConnections = hikariDataSource.getHikariPoolMXBean().getActiveConnections();
//		int idleConnections = hikariDataSource.getHikariPoolMXBean().getIdleConnections();
//		int threadsAwaitingConnection = hikariDataSource.getHikariPoolMXBean().getThreadsAwaitingConnection();
//
//		return String.format("Total Connections: %d, Active Connections: %d, Idle Connections: %d, Threads Awaiting Connection: %d",
//				totalConnections, activeConnections, idleConnections, threadsAwaitingConnection);
//	}


    public JpaVendorAdapter firstJpaVendorAdapter() {
        return new HibernateJpaVendorAdapter();
    }

    private Properties commonJpaProperties() {
        Properties properties = new Properties();
        properties.put(ApplicationConstant.HIBERNATE_DIALECT,
                environment.getRequiredProperty("db1.jpa.properties.hibernate.dialect"));
        properties.put(ApplicationConstant.HIBERNATE_SHOW_SQL, environment.getRequiredProperty("db1.jpa.show-sql"));
        properties.put(ApplicationConstant.HIBERNATE_FORMAT_SQL,
                environment.getRequiredProperty(ApplicationConstant.HIBERNATE_FORMAT_SQL));
        properties.put("hibernate.ddl-auto", environment.getRequiredProperty("db1.jpa.hibernate.ddl-auto"));

        return properties;
    }

    @Primary
    @Bean(name = ApplicationConstant.FIRST_ENTITY_MANAGER)
    public LocalContainerEntityManagerFactoryBean firstEntityManagerFactory() {
        try {
            LocalContainerEntityManagerFactoryBean localContainerEntityManagerFactoryBean = new LocalContainerEntityManagerFactoryBean();
            localContainerEntityManagerFactoryBean.setDataSource(firstDataSource());
            localContainerEntityManagerFactoryBean.setPackagesToScan(ApplicationConstant.FIRST_MODAL_PACKAGE);
            localContainerEntityManagerFactoryBean
                    .setPersistenceUnitName(ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME);
            localContainerEntityManagerFactoryBean.setJpaVendorAdapter(firstJpaVendorAdapter());
            localContainerEntityManagerFactoryBean.setJpaProperties(commonJpaProperties());

            return localContainerEntityManagerFactoryBean;

        } catch (Exception e) {
            logger.error("DSConfiguration.LocalContainerEntityManagerFactoryBean(): " + e.getMessage());
        }
        return new LocalContainerEntityManagerFactoryBean();
    }

    @Primary
    @Bean(name = ApplicationConstant.FIRST_TRANSACTION_MANAGER)
    public PlatformTransactionManager firstTransactionManager(
            EntityManagerFactory firstEntityManager) {
        try {
            return new JpaTransactionManager(firstEntityManager);
        } catch (Exception e) {
            logger.error("DSConfiguration.firstTransactionManager(): " + e.getMessage());
        }
        return new JpaTransactionManager();
    }

    @Bean(name = ApplicationConstant.FIRST_JDBC_TEMPLATE)
    public JdbcTemplate firstJdbcTemplate(DataSource firstDataSource) {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(firstDataSource);
        jdbcTemplate.setResultsMapCaseInsensitive(true);
        return jdbcTemplate;
    }

    @Bean(name = "transactionManager")
    public HibernateTransactionManager transactionManager(SessionFactory s) {
        HibernateTransactionManager txManager = new HibernateTransactionManager();
        txManager.setSessionFactory(s);
        return txManager;
    }

    @Bean(name = "sessionFactory")
    public LocalSessionFactoryBean sessionFactory() throws Exception {
        LocalSessionFactoryBean sessionFactory = new LocalSessionFactoryBean();
        sessionFactory.setDataSource(firstDataSource());
        sessionFactory.setPackagesToScan(new String[]{ApplicationConstant.FIRST_MODAL_PACKAGE});
        sessionFactory.setHibernateProperties(commonJpaProperties());
        return sessionFactory;
    }
}
