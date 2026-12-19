package com.audioeditor.client;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientApp extends JFrame {
    private final JTextField serverIpField;
    private final JTextField serverPortField;
    private final JButton connectButton;
    private final JButton helpButton;
    private final JTextField commandField;
    private final JButton sendButton;
    private final JTextArea responseArea;

    private Socket clientSocket;
    private PrintWriter out;
    private BufferedReader in;
    private volatile boolean isConnected = false;

    public ClientApp() {
        setTitle("Audio Editor Client");
        setSize(680, 440);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));

        JPanel serverPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 5));
        serverPanel.add(new JLabel("Server IP:"));
        serverIpField = new JTextField("localhost", 14);
        serverPanel.add(serverIpField);

        serverPanel.add(new JLabel("Port:"));
        serverPortField = new JTextField("5514", 6);
        serverPanel.add(serverPortField);

        connectButton = new JButton("Connect");
        connectButton.addActionListener(e -> connectToServer());
        serverPanel.add(connectButton);

        helpButton = new JButton("Help");
        helpButton.addActionListener(e -> showHelp());
        serverPanel.add(helpButton);

        JPanel commandPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 5));
        commandPanel.add(new JLabel("Command:"));
        commandField = new JTextField(38);
        commandField.addActionListener(e -> sendCommand());
        commandPanel.add(commandField);

        sendButton = new JButton("Send");
        sendButton.setEnabled(false);
        sendButton.addActionListener(e -> sendCommand());
        commandPanel.add(sendButton);

        topPanel.add(serverPanel);
        topPanel.add(commandPanel);
        add(topPanel, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel(new BorderLayout(5, 5));
        centerPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        JLabel responseLabel = new JLabel("Server Response:", SwingConstants.CENTER);
        centerPanel.add(responseLabel, BorderLayout.NORTH);

        responseArea = new JTextArea();
        responseArea.setEditable(false);
        responseArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        centerPanel.add(new JScrollPane(responseArea), BorderLayout.CENTER);
        add(centerPanel, BorderLayout.CENTER);
    }

    private void connectToServer() {
        if (isConnected) {
            JOptionPane.showMessageDialog(this, "Already connected to the server.", "Info",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String serverIp = serverIpField.getText().trim();
        int serverPort;
        try {
            serverPort = Integer.parseInt(serverPortField.getText().trim());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Port must be a number.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        try {
            clientSocket = new Socket(serverIp, serverPort);
            out = new PrintWriter(
                    new OutputStreamWriter(clientSocket.getOutputStream(), StandardCharsets.UTF_8), true);
            in = new BufferedReader(
                    new InputStreamReader(clientSocket.getInputStream(), StandardCharsets.UTF_8));
            isConnected = true;
            sendButton.setEnabled(true);

            Thread readerThread = new Thread(this::receiveResponses);
            readerThread.setDaemon(true);
            readerThread.start();

            JOptionPane.showMessageDialog(this,
                    "Connected to server at " + serverIp + ":" + serverPort + ".",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to connect to server: " + e.getMessage(),
                    "Connection Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void sendCommand() {
        if (!isConnected) {
            JOptionPane.showMessageDialog(this, "Not connected to the server.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        String command = commandField.getText().trim();
        if (!command.isEmpty()) {
            out.println(command);
            commandField.setText("");
        }
    }

    private void receiveResponses() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                appendResponse(line);
            }
        } catch (IOException e) {
            appendResponse("Connection lost: " + e.getMessage());
        } finally {
            isConnected = false;
            SwingUtilities.invokeLater(() -> sendButton.setEnabled(false));
            try {
                if (clientSocket != null) {
                    clientSocket.close();
                }
            } catch (IOException ignored) {
            }
        }
    }

    private void appendResponse(String response) {
        SwingUtilities.invokeLater(() -> {
            responseArea.append(response + "\n");
            responseArea.setCaretPosition(responseArea.getDocument().getLength());
        });
    }

    private void showHelp() {
        JDialog helpDialog = new JDialog(this, "Available Commands", false);
        helpDialog.setSize(760, 440);
        helpDialog.setLocationRelativeTo(this);
        helpDialog.setLayout(new BorderLayout(8, 8));

        String commandsDescription = String.join("\n",
                "Available Commands:",
                "- open <file_path> <format> <track_name>: Open an audio track.",
                "- sat <track_name_or_index>: Select an audio track.",
                "- waveform: Plot the waveform of the current track.",
                "- copy: Copy audio data.",
                "- paste: Paste audio data.",
                "- cut: Cut audio data.",
                "- deform <start_time> <end_time> <effect_type>: Apply effects like reverse or speedup.",
                "- add_track <file_path> <format> <track_name>: Add a new audio track.",
                "- mix <new_track_name> <track1> <track2>...: Mix multiple tracks into one.",
                "- lat: List all audio tracks.",
                "- rat <track_name>: Remove an audio track by name.",
                "- duration <track_name_or_index>: Get the duration of the track.",
                "- select_segment <start_time> <end_time>: Select an audio segment (seconds).",
                "    - copy-segment",
                "    - paste-segment <paste_time>",
                "    - cut-segment",
                "- pitch_shift <amount>: Apply pitch shift.",
                "- sct <output_path> <format>: Save the current track.",
                "- encode <format>: Encode audio to the specified format.",
                "- split <track_name_or_index> <start_time> <end_time>: Split an audio track.",
                "- list_logs: Show command history from SQLite database."
        );

        JTextArea helpText = new JTextArea(commandsDescription);
        helpText.setEditable(false);
        helpText.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        helpText.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        helpDialog.add(new JScrollPane(helpText), BorderLayout.CENTER);

        JButton closeBtn = new JButton("Close");
        closeBtn.addActionListener(e -> helpDialog.dispose());
        JPanel btnPanel = new JPanel();
        btnPanel.add(closeBtn);
        helpDialog.add(btnPanel, BorderLayout.SOUTH);

        helpDialog.setVisible(true);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> new ClientApp().setVisible(true));
    }
}
