import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class TcpServer {
    public static AtomicInteger clientIdCounter = new AtomicInteger(1);
    public static void main(String[] args){
        System.out.println("DA");
        new Thread(TcpServer::tcpServer).start();
    }

    public static void tcpServer(){
        try(ServerSocket serverSocket = new ServerSocket(5555)){
            while (true){
                Socket clientSocket = serverSocket.accept();
                new Thread(()->handleClient(clientSocket)).start();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void handleClient(Socket socket){
        try(var out = new ObjectOutputStream(socket.getOutputStream());
            var in = new ObjectInputStream(socket.getInputStream())){

            int clientId = clientIdCounter.getAndIncrement();
            System.out.println("Clint conectat cu id "+clientId);

            synchronized (clients){
                clients.add(new ClientHandler(out, in, socket, clientId));
            }

            while (true){
                byte[] msg = (byte[])in.readObject();
                System.out.println("Received from client " + clientId + ": " +
                        HexFormat.of().formatHex(msg));

                synchronized (clients){
                    for(var c : clients){
                        if(c.id!=clientId){
                            c.out.writeObject(msg);
                            c.out.flush();
                        }
                    }
                }
            }

        } catch (IOException | ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    static class ClientHandler{
        ObjectOutputStream out;
        ObjectInputStream in;
        Socket socket;
        int id;

        public ClientHandler(ObjectOutputStream out, ObjectInputStream in, Socket socket,
                             int id) {
            this.out = out;
            this.in = in;
            this.socket = socket;
            this.id = id;
        }
    }
    static final List<ClientHandler> clients = new ArrayList<>();
}
