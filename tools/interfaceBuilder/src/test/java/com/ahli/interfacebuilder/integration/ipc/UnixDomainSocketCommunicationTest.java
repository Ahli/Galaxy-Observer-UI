// This is an open source non-commercial project. Dear PVS-Studio, please check it.
// PVS-Studio Static Code Analyzer for C, C++ and C#: http://www.viva64.com

package com.ahli.interfacebuilder.integration.ipc;

import com.ahli.interfacebuilder.integration.CommandLineParams;
import com.ahli.interfacebuilder.ui.AppController;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@Execution(ExecutionMode.SAME_THREAD)
final class UnixDomainSocketCommunicationTest {
	
	private static final String SOCKET_FILE_NAME = "test.sock";
	
	@TempDir
	Path tempDir;
	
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
	void testIsAvailableWhenSocketFileDoesNotExist() throws IOException {
		final Path socket = socketPath();
		try (final UnixDomainSocketCommunication ipc = new UnixDomainSocketCommunication(socket)) {
			assertTrue(ipc.isAvailable(), "Socket should be available when file does not exist");
		}
	}
	
	private Path socketPath() {
		return tempDir.resolve(SOCKET_FILE_NAME);
	}
	
	@Test
	void testIsAvailableDeletesOrphanedSocketFile() throws IOException {
		final Path socket = socketPath();
		Files.createFile(socket);
		assertTrue(Files.exists(socket), "Precondition: orphaned file should exist");
		
		try (final UnixDomainSocketCommunication ipc = new UnixDomainSocketCommunication(socket)) {
			assertTrue(ipc.isAvailable(), "Orphaned socket file should be reported as available");
			assertFalse(Files.exists(socket), "Orphaned socket file should have been deleted");
		}
	}
	
	@Test
	void testIsAvailableReturnsFalseWhenServerIsListening() throws IOException {
		final Path socket = socketPath();
		try (final UnixDomainSocketCommunication ipc = new UnixDomainSocketCommunication(socket)) {
			final IpcServerThread serverThread = ipc.actAsServer();
			assertNotNull(serverThread, "Server thread should not be null");
			assertFalse(ipc.isAvailable(), "Socket should not be available while server is listening");
		}
	}
	
	@Test
	void testCloseDeletesSocketFileAndIsIdempotent() throws IOException {
		final Path socket = socketPath();
		final UnixDomainSocketCommunication ipc = new UnixDomainSocketCommunication(socket);
		ipc.actAsServer();
		assertTrue(Files.exists(socket), "Socket file should exist while server is running");
		
		ipc.close();
		assertFalse(Files.exists(socket), "Socket file should be deleted after close");
		assertTrue(ipc.isAvailable(), "Socket should be available after close");
		
		// second close should be a safe no-op
		ipc.close();
	}
	
	@Test
	void testSendToServerReturnsFalseWhenNoServerListening() throws IOException {
		final Path socket = socketPath();
		try (final UnixDomainSocketCommunication ipc = new UnixDomainSocketCommunication(socket)) {
			assertFalse(ipc.sendToServer("--compile=somePath"), "Sending without a server should return false");
		}
	}
	
	@Test
	void testSendToServerWithCompilePathInvokesBuildStartReplayExit() throws IOException {
		final Path socket = socketPath();
		final AppController appController = mock(AppController.class);
		try (final UnixDomainSocketCommunication server = new UnixDomainSocketCommunication(socket);
		     final UnixDomainSocketCommunication client = new UnixDomainSocketCommunication(socket)) {
			final IpcServerThread serverThread = server.actAsServer();
			serverThread.setAppController(appController);
			
			final boolean result =
					client.sendToServer("--compile=D:\\test\\My.StormInterface\\Base.StormData\\UI\\Layout");
			assertTrue(result, "Client should receive completion from server");
			
			final ArgumentCaptor<CommandLineParams> captor = ArgumentCaptor.forClass(CommandLineParams.class);
			verify(appController).buildStartReplayExit(captor.capture());
			final CommandLineParams captured = captor.getValue();
			assertTrue(captured.isHasParamCompilePath(), "compile path flag should be set");
			assertEquals("D:\\test\\My.StormInterface", captured.getParamCompilePath(), "compile path should match");
		}
	}
	
	@Test
	void testSendToServerWithRunPathInvokesRunGameWithReplay() throws IOException {
		final Path socket = socketPath();
		final AppController appController = mock(AppController.class);
		try (final UnixDomainSocketCommunication server = new UnixDomainSocketCommunication(socket);
		     final UnixDomainSocketCommunication client = new UnixDomainSocketCommunication(socket)) {
			final IpcServerThread serverThread = server.actAsServer();
			serverThread.setAppController(appController);
			
			final String replayPath = "D:\\replays\\match.SC2Replay";
			final boolean result = client.sendToServer("--run=" + replayPath);
			assertTrue(result, "Client should receive completion from server");
			
			final ArgumentCaptor<CommandLineParams> captor = ArgumentCaptor.forClass(CommandLineParams.class);
			verify(appController).runGameWithReplay(captor.capture());
			final CommandLineParams captured = captor.getValue();
			assertFalse(captured.isHasParamCompilePath(), "compile path flag should not be set");
			assertEquals(replayPath, captured.getParamRunPath(), "run path should match");
		}
	}
	
	@Test
	void testSendToServerWithNullAppControllerCompletes() throws IOException {
		final Path socket = socketPath();
		try (final UnixDomainSocketCommunication server = new UnixDomainSocketCommunication(socket);
		     final UnixDomainSocketCommunication client = new UnixDomainSocketCommunication(socket)) {
			server.actAsServer();
			
			final boolean result = client.sendToServer("--compile=D:\\test\\Base.StormData\\UI\\Layout");
			assertTrue(result, "Client should complete even when AppController is null");
		}
	}
	
	@Test
	void testActAsServerReplacesPreviousServer() throws IOException {
		final Path socket = socketPath();
		final AppController appController = mock(AppController.class);
		try (final UnixDomainSocketCommunication server = new UnixDomainSocketCommunication(socket);
		     final UnixDomainSocketCommunication client = new UnixDomainSocketCommunication(socket)) {
			server.actAsServer();
			final IpcServerThread secondServer = server.actAsServer();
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
		final Path socket = socketPath();
		final UnixDomainSocketAddress address = UnixDomainSocketAddress.of(socket);
		final AppController appController = mock(AppController.class);
		try (final UnixDomainSocketCommunication server = new UnixDomainSocketCommunication(socket);
		     final UnixDomainSocketCommunication client = new UnixDomainSocketCommunication(socket)) {
			final IpcServerThread serverThread = server.actAsServer();
			serverThread.setAppController(appController);
			
			// empty disconnect
			try (final SocketChannel ignored = SocketChannel.open(address)) {
				// close immediately without sending bytes
			}
			
			// malformed short message (< 2 chars)
			try (final SocketChannel shortClient = SocketChannel.open(address)) {
				shortClient.write(ByteBuffer.wrap("x".getBytes(StandardCharsets.UTF_8)));
				shortClient.shutdownOutput();
				final ByteBuffer readBuf = ByteBuffer.allocate(64);
				shortClient.read(readBuf);
			}
			
			// server should still handle valid requests
			assertTrue(client.sendToServer("--run=D:\\replays\\after.SC2Replay"));
			final ArgumentCaptor<CommandLineParams> captor = ArgumentCaptor.forClass(CommandLineParams.class);
			verify(appController).runGameWithReplay(captor.capture());
			assertEquals("D:\\replays\\after.SC2Replay", captor.getValue().getParamRunPath());
		}
	}
	
}
