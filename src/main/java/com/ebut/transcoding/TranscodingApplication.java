package com.ebut.transcoding;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@EnableScheduling
@SpringBootApplication
public class TranscodingApplication {

	public static void main(String[] args) {
		SpringApplication.run(TranscodingApplication.class, args);
		var cmds = new ArrayList<String>();
		cmds.add("ffmpeg");
		cmds.add("-version");

		ProcessBuilder processBuilder = new ProcessBuilder(cmds);
		processBuilder.redirectErrorStream(true);
		try {
			Process process = processBuilder.start();

			process.getInputStream()
					.transferTo(System.out);

			int exitCode = process.waitFor();

			System.out.println("FFmpeg exit code: " + exitCode);
		} catch (InterruptedException | IOException e) {
            throw new RuntimeException(e);
        }
    }

}
