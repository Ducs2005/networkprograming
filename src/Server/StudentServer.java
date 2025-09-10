package Server;

import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class StudentServer {
    static List<Socket> clients = new ArrayList<>();
    private static Connection conn;

    public static void main(String[] args) throws Exception {
        // Kết nối MySQL
        String url = "jdbc:mysql://localhost:3306/quanlyhocsinh1"; // đổi yourdb thành tên DB
        String user = "root"; // user MySQL
        String pass = "";     // password MySQL
        conn = DriverManager.getConnection(url, user, pass);
        System.out.println("Connected to DB");

        // Mở server socket
        ServerSocket serverSocket = new ServerSocket(1234);
        System.out.println("Server started...");

        while (true) {
            Socket clientSocket = serverSocket.accept();
            clients.add(clientSocket);
            new Thread(new ClientHandler(clientSocket, conn)).start();
        }
    }

    // Gửi message cho tất cả client
    public static void broadcast(String message) {
        synchronized (clients) {
            for (Socket s : clients) {
                try {
                    new PrintWriter(s.getOutputStream(), true).println(message);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }
}

class ClientHandler implements Runnable {
    private Socket socket;
    private BufferedReader in;
    private Connection conn;

    public ClientHandler(Socket socket, Connection conn) throws IOException {
        this.socket = socket;
        this.conn = conn;
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
    }
    @Override
    public void run() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("ADD|")) {
                    handleAdd(line.substring(4));
                } else if (line.startsWith("EDIT|")) {
                    handleEdit(line.substring(5));
                } else if (line.startsWith("DELETE|")) {
                    handleDelete(line.substring(7));
                } else if (line.equals("LIST")) {
                    handleList();
                }
                System.out.println(StudentServer.clients.toString());

            }
        } catch (IOException e) {
            System.out.println("Client disconnected: " + socket);
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            synchronized (StudentServer.class) {
                StudentServer.clients.remove(socket);
            }
        }
    }
    private void handleList() {
        try {
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            Statement st = conn.createStatement();
            ResultSet rs = st.executeQuery("SELECT * FROM student");
            while (rs.next()) {
                String row = rs.getInt("student_id") + "|" +
                             rs.getString("full_name") + "|" +
                             rs.getString("gender") + "|" +
                             rs.getString("email") + "|" +
                             rs.getString("phone") + "|" +
                             rs.getString("address") + "|" +
                             rs.getDate("enrollment_date").toString();
                out.println(row);
            }
            out.println("END");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    // ---------------- HANDLE ADD ----------------
    private void handleAdd(String data) {
        try {
            String[] parts = data.split("\\|");
            String sql = "INSERT INTO student (full_name, gender, email, phone, address, enrollment_date) " +
                         "VALUES (?, ?, ?, ?, ?, ?)";
            PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, parts[0]); // name
            ps.setString(2, parts[1]); // gender
            ps.setString(3, parts[2]); // email
            ps.setString(4, parts[3]); // phone
            ps.setString(5, parts[4]); // address
            ps.setDate(6, Date.valueOf(parts[5])); // enrollment_date
            ps.executeUpdate();

            ResultSet rs = ps.getGeneratedKeys();
            if (rs.next()) {
                int id = rs.getInt(1);
                String msg = id + "|" + parts[0] + "|" + parts[1] + "|" + parts[2] + "|" +
                             parts[3] + "|" + parts[4] + "|" + parts[5];
                StudentServer.broadcast("ADDED|" + msg);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ---------------- HANDLE EDIT ----------------
    private void handleEdit(String data) {
        try {
            String[] parts = data.split("\\|");
            String sql = "UPDATE student SET full_name=?, gender=?, email=?, phone=?, address=?, enrollment_date=? " +
                         "WHERE student_id=?";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, parts[1]); // name
            ps.setString(2, parts[2]); // gender
            ps.setString(3, parts[3]); // email
            ps.setString(4, parts[4]); // phone
            ps.setString(5, parts[5]); // address
            ps.setDate(6, Date.valueOf(parts[6])); // enrollment_date
            ps.setInt(7, Integer.parseInt(parts[0])); // id
            ps.executeUpdate();

            String msg = String.join("|", parts);
            StudentServer.broadcast("EDITED|" + msg);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ---------------- HANDLE DELETE ----------------
    private void handleDelete(String idStr) {
        try {
            int id = Integer.parseInt(idStr);
            String sql = "DELETE FROM student WHERE student_id=?";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setInt(1, id);
            ps.executeUpdate();

            StudentServer.broadcast("DELETED|" + id);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
