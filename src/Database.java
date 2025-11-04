import chat.User;
import io.github.cdimascio.dotenv.Dotenv;

import java.math.BigInteger;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

public class Database {
    public static Dotenv dotenv = Dotenv.load();
    public static String connString = "jdbc:postgresql://" + dotenv.get("DB_HOST")
            +":"+dotenv.get("DB_PORT")+"/"+dotenv.get("DB_DATABASE");
    public static String user = dotenv.get("DB_USER");
    public static String password = dotenv.get("DB_PASSWORD");
    public static void main(String[] args){
        System.out.println("DA");
        /*createTableUsers();
        createTableGroupChats();
        createTableGroupMembers();
        createTableUserLogs();
        createTableMessages();*/
        /*insertUser("user1","$argon2i$v=19$m=65536,t=3,p=2$ryHhVPoar5wPMpBAdGCfXg$/VpbEnvKt2wCNMK58uyNomrYgs8gvK0KLZ8b51Gf38U",
                "2VbHHVOhQajLbIJss2FkwzZOyMkXW6BCzkrD4Nue+QtwLPBN8/wsHjTaB1+JNPqcYyc=", System.currentTimeMillis());*/
        /*insertUser("user2","$argon2i$v=19$m=65536,t=3,p=2$1mrykwhmGo6va01bp45C1w$FV4ChiR+Y31WuhAyjUFdftIRxhuWIMb88e+ivK5Xur0",
                "1i4Y6GRQqzkyE9A6B7NtrlRXy1/gqjuBe8FPnCdWKcxNy3cewFX+1sbTK3pfvsM8vI4=", System.currentTimeMillis());*/
        selectUsers();
    }

    public static void createTableUsers(){
        try(var connection = DriverManager.getConnection(connString, user, password);
        var stmt = connection.createStatement()){

            String query = """
                    CREATE TABLE IF NOT EXISTS USERS(
                        id SERIAL PRIMARY KEY,
                        username VARCHAR(100) NOT NULL,
                        password_hash VARCHAR(255) NOT NULL,
                        salt VARCHAR(100) NOT NULL,
                        created_at BIGINT
                    );
                    """;

            stmt.executeUpdate(query);

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static void selectUsers(){
        try(var connection = DriverManager.getConnection(connString, user, password);
        var stmt = connection.createStatement()){

            String query = "SELECT * FROM USERS";
            ResultSet rs = stmt.executeQuery(query);

            while (rs.next()){

                int id = rs.getInt("id");
                String username = rs.getString("username");
                String passwordHash = rs.getString("password_hash");
                String salt = rs.getString("salt");
                long createdAt = rs.getLong("created_at");


                System.out.println(id+" "+username);
            }

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static void insertUser(String username, String passwordHash,
                                  String salt, long createdAt){
        String query = """
            INSERT INTO users(username, password_hash, salt, created_at)
            VALUES (?, ?, ?, ?)
            """;

        try(var connection = DriverManager.getConnection(connString, user, password);
        PreparedStatement ps = connection.prepareStatement(query)){

            ps.setString(1,username);
            ps.setString(2,passwordHash);
            ps.setString(3,salt);
            ps.setLong(4, createdAt);

            ps.executeUpdate();
            System.out.println("User inserted succesfully ");

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static User selectUserByUsername(String usernameData){
        User userData = null;

        String query = """
                SELECT id, username, password_hash, salt, created_at
                FROM USERS WHERE username = ?;
               """;

        try(var connection = DriverManager.getConnection(connString, user, password);
        PreparedStatement ps = connection.prepareStatement(query)){

            ps.setString(1,usernameData);
            ResultSet rs = ps.executeQuery();

            if (rs.next()){

                int id = rs.getInt("id");
                String username = rs.getString("username");
                String passwordHash = rs.getString("password_hash");
                String salt = rs.getString("salt");
                long createdAt = rs.getLong("created_at");

                userData = new User(id, username, passwordHash, salt, createdAt);
            }

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }

        return userData;
    }

    public static void createTableUserLogs(){
        try(var connection = DriverManager.getConnection(connString, user, password);
        var stmt =connection.createStatement()){

                String query = """
                        CREATE TABLE IF NOT EXISTS USER_LOGS(
                            id SERIAL PRIMARY KEY,
                            id_user INTEGER,
                            action_type VARCHAR(100),
                            log_timestamp BIGINT,
                            ip_address VARCHAR(50),
                            FOREIGN KEY(id_user) REFERENCES USERS(id)
                        );
                        """;

                stmt.executeUpdate(query);

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static void createTableGroupMembers(){
        try(var connection = DriverManager.getConnection(connString, user, password);
        var stmt = connection.createStatement()){

            String query = """
                    CREATE TABLE IF NOT EXISTS GROUP_MEMBERS(
                        id_group INTEGER,
                        id_user INTEGER,
                        PRIMARY KEY(id_group, id_user),
                        FOREIGN KEY(id_group) REFERENCES GROUP_CHATS(id) ON DELETE CASCADE,
                        FOREIGN KEY(id_user) REFERENCES USERS(id) ON DELETE CASCADE
                    );
                    """;

                    stmt.executeUpdate(query);

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static void createTableGroupChats(){
        try(var connection = DriverManager.getConnection(connString, user, password);
        var stmt = connection.createStatement()){

            String query = """
                    CREATE TABLE IF NOT EXISTS GROUP_CHATS(
                        id SERIAL PRIMARY KEY,
                        name VARCHAR(200) NOT NULL,
                        aes_key BYTEA NOT NULL
                    );
                    """;

                    stmt.executeUpdate(query);

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static void createTableMessages(){
        try(var connection=DriverManager.getConnection(connString, user, password);
        var stmt = connection.createStatement()){

            String query = """
                    CREATE TABLE IF NOT EXISTS MESSAGES(
                        id SERIAL PRIMARY KEY,
                        content BYTEA NOT NULL,
                        log_timestamp BIGINT NOT NULL,
                        id_sender INTEGER NOT NULL,
                        id_group INTEGER NOT NULL,
                        FOREIGN KEY(id_sender) REFERENCES USERS(id) ON DELETE CASCADE,
                        FOREIGN KEY(id_group) REFERENCES GROUP_CHATS(id) ON DELETE CASCADE
                    );
                    """;

            stmt.executeUpdate(query);

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public static void insertMessage(byte[] content, long timestamp, int senderId, int groupId){
        String query = """
                INSERT INTO MESSAGES(content, log_timestamp, id_sender, id_group)
                VALUES(?,?,?,?);
                """;
        try(var connection = DriverManager.getConnection(connString, user, password);
        PreparedStatement ps = connection.prepareStatement(query)){

            ps.setBytes(1, content);
            ps.setLong(2, timestamp);
            ps.setInt(3, senderId);
            ps.setInt(4, groupId);

            ps.executeUpdate();
            System.out.println("Message inserted sucessfully ");

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}

