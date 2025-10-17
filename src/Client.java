import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.HexFormat;
import java.util.Scanner;

public class Client {
    public static void main(String[] args){
        System.out.println("DA");
        new Thread(Client::tcpClient).start();
    }

    public static void tcpClient(){
        try(var socket = new Socket("localhost", 5555);
            var out = new ObjectOutputStream(socket.getOutputStream());
            var in = new ObjectInputStream(socket.getInputStream())){

            Scanner scanner = new Scanner(System.in);

            new Thread(()->{
                try {
                    while (true) {
                        byte[] msg = (byte[]) in.readObject();
                        String text = new String(msg);
                        System.out.println("Friend "+ text);
                    }
                } catch (IOException | ClassNotFoundException e) {
                    throw new RuntimeException(e);
                }
            }).start();

            while (true){
                String msg = scanner.nextLine();

                out.writeObject(msg.getBytes());
                out.flush();
            }

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
