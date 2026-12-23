package com.maxkb4j.application.service;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.InvalidSkillBaseUrlException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 将应用导出为 Skills 压缩包，与 Python MaxKB 的 ApplicationAPI.ExportSkills 保持一致。
 */
@RequiredArgsConstructor
@Service
public class ApplicationSkillExportService {

    /** 对话入口路径，与 MaxKB 的 CHAT_PATH 保持一致 */
    private static final String CHAT_PATH = "/chat";
    private static final String SKILL_SCRIPT_PATH = "skill/skill_script";

    private final IApplicationService applicationService;

    public void exportSkills(String id, String baseUrl, HttpServletRequest request, HttpServletResponse response) throws IOException {
        String siteUrl = StringUtils.hasText(baseUrl) ? baseUrl : defaultSiteUrl(request);
        String chatBaseUrl = getChatBaseUrl(siteUrl);
        ApplicationEntity application = applicationService.getById(id);
        if (application == null) {
            throw new ApiException("application.not.found");
        }
        String skillName = getSkillName(application);
        byte[] content = buildApplicationSkillZip(application, skillName, chatBaseUrl);

        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + skillName + ".zip\"");
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
    }

    /**
     * 缺省使用当前请求地址，等价于 Django 的 request.build_absolute_uri("/")。
     */
    private String defaultSiteUrl(HttpServletRequest request) {
        String scheme = StringUtils.hasText(request.getScheme()) ? request.getScheme() : "http";
        String host = request.getHeader("Host");
        if (StringUtils.hasText(host)) {
            return scheme + "://" + host + "/";
        }
        int port = request.getServerPort();
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        return scheme + "://" + request.getServerName() + (defaultPort || port <= 0 ? "" : ":" + port) + "/";
    }

    /**
     * 校验 MaxKB 站点地址（协议 + 主机 + 端口，可带路径前缀）并拼上对话路径。
     * 地址会写入 .env，必须拒绝换行等字符，避免注入额外配置。
     */
    public static String getChatBaseUrl(String siteUrl) {
        String trimmed = siteUrl == null ? "" : siteUrl.trim();
        if (trimmed.isEmpty() || trimmed.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidSkillBaseUrlException();
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null
                    || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || !StringUtils.hasText(uri.getHost())
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null
                    || uri.getPort() < -1
                    || uri.getPort() > 65535) {
                throw new InvalidSkillBaseUrlException();
            }
        } catch (IllegalArgumentException e) {
            throw new InvalidSkillBaseUrlException();
        }
        return trimmed.replaceAll("/+$", "") + CHAT_PATH;
    }

    /**
     * Skills 规范要求 name 仅含小写字母、数字和连字符，中文名称回退为应用 ID。
     */
    public static String getSkillName(ApplicationEntity application) {
        String name = application.getName() == null ? "" : application.getName().toLowerCase(Locale.ROOT);
        name = name.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (name.isEmpty()) {
            String id = application.getId() == null ? "" : application.getId();
            name = "application-" + id.substring(0, Math.min(8, id.length()));
        }
        return name.substring(0, Math.min(64, name.length()));
    }

    public static byte[] buildApplicationSkillZip(ApplicationEntity application, String baseUrl) {
        return buildApplicationSkillZip(application, getSkillName(application), baseUrl);
    }

    private static byte[] buildApplicationSkillZip(ApplicationEntity application, String skillName, String baseUrl) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ZipOutputStream zipFile = new ZipOutputStream(buffer, StandardCharsets.UTF_8)) {
            writeEntry(zipFile, skillName + "/SKILL.md", buildSkillMd(application, skillName));
            writeEntry(zipFile, skillName + "/scripts/maxkb.py", loadSkillScript());
            writeEntry(zipFile, skillName + "/.env", buildEnv(application, baseUrl));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to build skill zip", e);
        }
        return buffer.toByteArray();
    }

    private static void writeEntry(ZipOutputStream zipFile, String path, String content) throws IOException {
        zipFile.putNextEntry(new ZipEntry(path));
        zipFile.write(content.getBytes(StandardCharsets.UTF_8));
        zipFile.closeEntry();
    }

    private static String loadSkillScript() {
        try (InputStream in = ApplicationSkillExportService.class.getClassLoader().getResourceAsStream(SKILL_SCRIPT_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Skill script not found: " + SKILL_SCRIPT_PATH);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load skill script", e);
        }
    }

    private static String buildEnv(ApplicationEntity application, String baseUrl) {
        return String.join("\n",
                "MAXKB_BASE_URL=" + baseUrl,
                "MAXKB_APPLICATION_ID=" + (application.getId() == null ? "" : application.getId()),
                "MAXKB_API_KEY=",
                "");
    }

    public static String buildSkillMd(ApplicationEntity application, String skillName) {
        String appName = application.getName() == null ? "" : application.getName();
        String desc = application.getDesc() == null ? "" : application.getDesc();
        // 与 Python " ".join((...).split()) 一致：折叠所有空白字符
        String description = (desc.isEmpty() ? appName : desc).trim().replaceAll("\\s+", " ");
        description = description + " Use this skill to ask the MaxKB application \"" + appName + "\".";
        if (description.length() > 1024) {
            description = description.substring(0, 1024);
        }
        List<String> lines = new ArrayList<>(List.of(
                "---",
                "name: " + skillName,
                // JSON 字符串即合法的 YAML 双引号字符串，避免描述中的冒号等字符破坏 frontmatter
                "description: " + toJsonString(description),
                "---",
                "",
                "# " + appName,
                ""
        ));
        if (!desc.isEmpty()) {
            lines.add(desc);
            lines.add("");
        }
        lines.addAll(List.of(
                "## Commands",
                "",
                "The script keeps a local list of conversations and a current conversation in "
                        + "`.maxkb_state.json` in this skill's directory, per application. "
                        + "Every command accepts `--application-id <id>` (defaults to `MAXKB_APPLICATION_ID`).",
                "",
                "### chat",
                "",
                "Send one message in the current conversation. If there is no current conversation, a new one is "
                        + "started and becomes current.",
                "",
                "```bash",
                "python " + skillName + "/scripts/maxkb.py chat \"<message>\" [--form-data '<json>']",
                "```",
                "",
                "- `--form-data`: JSON object of application input fields",
                "",
                "Prints JSON `{application_id, chat_id, answer}`. On application failure it also has `errors` "
                        + "and exits with code 1.",
                "",
                "### open",
                "",
                "Start a new conversation and make it current.",
                "",
                "```bash",
                "python " + skillName + "/scripts/maxkb.py open [--title \"<title>\"]",
                "```",
                "",
                "- `--title`: conversation title; defaults to the first message sent in it",
                "",
                "Prints JSON `{application_id, chat_id, title}`.",
                "",
                "### chats",
                "",
                "List the local conversations, oldest first.",
                "",
                "```bash",
                "python " + skillName + "/scripts/maxkb.py chats",
                "```",
                "",
                "Prints JSON `{application_id, current, chats: [{index, chat_id, title, created_at, current}]}`. "
                        + "`title` is the title given to `open` or `rename`, otherwise the first message of the conversation.",
                "",
                "### switch",
                "",
                "Make a local conversation current.",
                "",
                "```bash",
                "python " + skillName + "/scripts/maxkb.py switch <index or chat_id>",
                "```",
                "",
                "Prints JSON `{application_id, chat_id, title}`.",
                "",
                "### rename",
                "",
                "Change the title of a local conversation.",
                "",
                "```bash",
                "python " + skillName + "/scripts/maxkb.py rename <index or chat_id> \"<title>\"",
                "```",
                "",
                "Prints JSON `{application_id, chat_id, title}`.",
                "",
                "### download",
                "",
                "Download a MaxKB file.",
                "",
                "```bash",
                "python " + skillName + "/scripts/maxkb.py download <file_id or link> [--output-dir <dir>]",
                "```",
                "",
                "- `<file_id or link>`: a file ID, or a link containing `oss/file/<file_id>` (e.g. `./oss/file/<id>`)",
                "- `--output-dir`: defaults to the current directory",
                "",
                "Prints JSON `{file_id, path}`.",
                ""
        ));
        List<JSONObject> fields = getUserInputFields(application);
        if (!fields.isEmpty()) {
            lines.addAll(List.of(
                    "## Input fields",
                    "",
                    "Pass these as a JSON object with `--form-data`:",
                    ""
            ));
            for (JSONObject field : fields) {
                Object labelObj = field.get("label");
                String label = labelObj instanceof JSONObject labelJson ? labelJson.getString("label") : String.valueOf(labelObj == null ? "" : labelObj);
                String required = field.getBooleanValue("required") ? "required" : "optional";
                String line = "- `" + field.getString("field") + "` (" + required + "): " + (label == null ? "" : label);
                lines.add(line.replaceAll("[: ]+$", ""));
            }
            lines.add("");
        }
        lines.addAll(List.of(
                "## Configuration",
                "",
                "Set `MAXKB_API_KEY` in `.env` to the chat user's API key (starting with `chat-`, created in the chat "
                        + "page's user settings). The chat user must have access to this application. "
                        + "Adjust `MAXKB_BASE_URL` if the MaxKB chat page is reached through another address.",
                ""
        ));
        return String.join("\n", lines);
    }

    private static List<JSONObject> getUserInputFields(ApplicationEntity application) {
        JSONObject workFlow = application.getWorkFlow();
        JSONArray nodes = workFlow == null ? null : workFlow.getJSONArray("nodes");
        if (nodes == null) {
            return List.of();
        }
        for (Object item : nodes) {
            if (!(item instanceof JSONObject node) || !"base-node".equals(node.getString("type"))) {
                continue;
            }
            JSONObject properties = node.getJSONObject("properties");
            JSONArray fields = properties == null ? null : properties.getJSONArray("user_input_field_list");
            if (fields == null) {
                return List.of();
            }
            List<JSONObject> result = new ArrayList<>();
            for (Object field : fields) {
                if (field instanceof JSONObject fieldJson) {
                    result.add(fieldJson);
                }
            }
            return result;
        }
        return List.of();
    }

    /** 生成与 Python json.dumps(ensure_ascii=False) 一致的双引号 JSON 字符串 */
    private static String toJsonString(String value) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
