// This is an open source non-commercial project. Dear PVS-Studio, please check it.
// PVS-Studio Static Code Analyzer for C, C++ and C#: http://www.viva64.com

package com.ahli.interfacebuilder.integration.ipc;

import com.ahli.interfacebuilder.integration.CommandLineParams;
import com.ahli.interfacebuilder.integration.log4j.InterProcessCommunicationAppender;
import com.ahli.interfacebuilder.ui.AppController;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.ArgumentCaptor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@Execution(ExecutionMode.SAME_THREAD)
final class TcpIpSocketCommunicationTest {
	
	@BeforeAll
	static void initJavaFxToolkit() {
		try {
			Platform.startup(() -> {
			});
		} catch (final IllegalStateException _) {
			// Toolkit already initialized
		}
	}
	
	@Test
	void testIsAvailableWhenPortIsFree() throws IOException {
		final int port = findFreePort();
		try (final TcpIpSocketCommunication ipc = new TcpIpSocketCommunication(port)) {
			assertTrue(ipc.isAvailable(), "Port should be available when nothing is listening");
		}
	}
	
	private static int findFreePort() throws IOException {
		try (final ServerSocket socket = new ServerSocket(
				0,
				1,
				InetAddress.getByAddress(new byte[] { 127, 0, 0, 1 }))) {
			return socket.getLocalPort();
		}
	}
	
	@Test
	void testIsAvailableReturnsFalseWhenServerIsListening() throws IOException {
		final int port = findFreePort();
		try (final TcpIpSocketCommunication ipc = new TcpIpSocketCommunication(port)) {
			final IpcServerThread serverThread = ipc.actAsServer();
			assertNotNull(serverThread, "Server thread should not be null");
			assertFalse(ipc.isAvailable(), "Port should not be available while server is listening");
		}
	}
	
	@Test
	void testActAsServerReturnsNullWhenPortAlreadyInUse() throws IOException {
		final int port = findFreePort();
		try (final TcpIpSocketCommunication first = new TcpIpSocketCommunication(port);
		     final TcpIpSocketCommunication second = new TcpIpSocketCommunication(port)) {
			assertNotNull(first.actAsServer(), "First server should start");
			assertNull(second.actAsServer(), "Second server on the same port should return null");
		}
	}
	
	@Test
	void testCloseReleasesPortAndIsIdempotent() throws IOException {
		final int port = findFreePort();
		final TcpIpSocketCommunication ipc = new TcpIpSocketCommunication(port);
		ipc.actAsServer();
		assertFalse(ipc.isAvailable(), "Port should be in use while server is running");
		
		ipc.close();
		assertTrue(ipc.isAvailable(), "Port should be available after close");
		
		// second close should be a safe no-op
		ipc.close();
	}
	
	@Test
	void testSendToServerReturnsFalseWhenNoServerListening() throws IOException {
		final int port = findFreePort();
		try (final TcpIpSocketCommunication ipc = new TcpIpSocketCommunication(port)) {
			assertFalse(ipc.sendToServer("--compile=somePath"), "Sending without a server should return false");
		}
	}
	
	@Test
	void testSendToServerWithCompilePathInvokesBuildStartReplayExit() throws IOException {
		final int port = findFreePort();
		final AppController appController = mock(AppController.class);
		doAnswer(_ -> {
			InterProcessCommunicationAppender.sendTerminationSignal();
			return null;
		}).when(appController).buildStartReplayExit(any(CommandLineParams.class));
		
		try (final TcpIpSocketCommunication server = new TcpIpSocketCommunication(port);
		     final TcpIpSocketCommunication client = new TcpIpSocketCommunication(port)) {
			final IpcServerThread serverThread = server.actAsServer();
			serverThread.setAppController(appController);
			
			final boolean result =
					client.sendToServer("--compile=D:\\test\\My.StormInterface\\Base.StormData\\UI\\Layout");
			assertTrue(result, "Client should receive #BYE from server");
			
			final ArgumentCaptor<CommandLineParams> captor = ArgumentCaptor.forClass(CommandLineParams.class);
			verify(appController).buildStartReplayExit(captor.capture());
			final CommandLineParams captured = captor.getValue();
			assertTrue(captured.isHasParamCompilePath(), "compile path flag should be set");
			assertEquals("D:\\test\\My.StormInterface", captured.getParamCompilePath(), "compile path should match");
		}
	}
	
	@Test
	void testSendToServerWithRunPathInvokesRunGameWithReplay() throws IOException {
		final int port = findFreePort();
		final AppController appController = mock(AppController.class);
		doAnswer(_ -> {
			InterProcessCommunicationAppender.sendTerminationSignal();
			return null;
		}).when(appController).runGameWithReplay(any(CommandLineParams.class));
		
		try (final TcpIpSocketCommunication server = new TcpIpSocketCommunication(port);
		     final TcpIpSocketCommunication client = new TcpIpSocketCommunication(port)) {
			final IpcServerThread serverThread = server.actAsServer();
			serverThread.setAppController(appController);
			
			final String replayPath = "D:\\replays\\match.SC2Replay";
			final boolean result = client.sendToServer("--run=" + replayPath);
			assertTrue(result, "Client should receive #BYE from server");
			
			final ArgumentCaptor<CommandLineParams> captor = ArgumentCaptor.forClass(CommandLineParams.class);
			verify(appController).runGameWithReplay(captor.capture());
			final CommandLineParams captured = captor.getValue();
			assertFalse(captured.isHasParamCompilePath(), "compile path flag should not be set");
			assertEquals(replayPath, captured.getParamRunPath(), "run path should match");
		}
	}
	
	@Test
	void testSendToServerWithNullAppControllerCompletes() throws IOException {
		final int port = findFreePort();
		try (final TcpIpSocketCommunication server = new TcpIpSocketCommunication(port);
		     final TcpIpSocketCommunication client = new TcpIpSocketCommunication(port)) {
			server.actAsServer();
			
			final boolean result = client.sendToServer("--compile=D:\\test\\Base.StormData\\UI\\Layout");
			assertTrue(result, "Client should complete even when AppController is null");
		}
	}
	
	@Test
	void testActAsServerReplacesPreviousServer() throws IOException {
		final int port = findFreePort();
		final AppController appController = mock(AppController.class);
		doAnswer(_ -> {
			InterProcessCommunicationAppender.sendTerminationSignal();
			return null;
		}).when(appController).runGameWithReplay(any(CommandLineParams.class));
		
		try (final TcpIpSocketCommunication server = new TcpIpSocketCommunication(port);
		     final TcpIpSocketCommunication client = new TcpIpSocketCommunication(port)) {
			server.actAsServer();
			final IpcServerThread secondServer = server.actAsServer();
			assertNotNull(secondServer, "Replaced server thread should not be null");
			secondServer.setAppController(appController);
			
			final boolean result = client.sendToServer("--run=D:\\replays\\second.SC2Replay");
			assertTrue(result, "Client should connect to the replaced server");
			
			final ArgumentCaptor<CommandLineParams> captor = ArgumentCaptor.forClass(CommandLineParams.class);
			verify(appController).runGameWithReplay(captor.capture());
			assertEquals("D:\\replays\\second.SC2Replay", captor.getValue().getParamRunPath());
		}
	}
	
	@Test
	void testServerSurvivesEmptyAndMalformedConnections() throws IOException {
		final int port = findFreePort();
		final InetAddress loopback = InetAddress.getByAddress(new byte[] { 127, 0, 0, 1 });
		final AppController appController = mock(AppController.class);
		doAnswer(_ -> {
			InterProcessCommunicationAppender.sendTerminationSignal();
			return null;
		}).when(appController).runGameWithReplay(any(CommandLineParams.class));
		
		try (final TcpIpSocketCommunication server = new TcpIpSocketCommunication(port);
		     final TcpIpSocketCommunication client = new TcpIpSocketCommunication(port)) {
			final IpcServerThread serverThread = server.actAsServer();
			serverThread.setAppController(appController);
			
			// empty disconnect
			try (final Socket ignored = new Socket(loopback, port)) {
				// close immediately without sending bytes
			}
			
			// malformed short message (< 2 chars)
			try (final Socket shortClient = new Socket(loopback, port);
			     final PrintWriter out = new PrintWriter(shortClient.getOutputStream(), true, StandardCharsets.UTF_8);
			     final BufferedReader in = new BufferedReader(new InputStreamReader(
					     shortClient.getInputStream(),
					     StandardCharsets.UTF_8))) {
				out.println("x");
				assertEquals("#BYE", in.readLine(), "Server should send termination signal for malformed message");
			}
			
			// server should still handle valid requests
			assertTrue(client.sendToServer("--run=D:\\replays\\after.SC2Replay"));
			final ArgumentCaptor<CommandLineParams> captor = ArgumentCaptor.forClass(CommandLineParams.class);
			verify(appController).runGameWithReplay(captor.capture());
			assertEquals("D:\\replays\\after.SC2Replay", captor.getValue().getParamRunPath());
		}
	}
	
}
