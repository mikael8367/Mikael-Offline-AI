package com.mikael.offlineai;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** GitHub tools exposed to the chat model. There is intentionally no delete or merge tool. */
public final class GitHubAgent {
    public interface Confirmation {
        boolean confirm(String action, String details) throws Exception;
    }

    private static final String API = "https://api.github.com";
    private static final int LIMIT = 1024 * 1024;

    private GitHubAgent() {}

    public static JSONArray toolDefinitions() throws Exception {
        JSONArray tools = new JSONArray();
        addTool(tools, "github_list_repositories", "Lista os repositórios que o token conectado pode acessar.",
                new JSONObject().put("type", "object").put("properties", new JSONObject())
                        .put("additionalProperties", false));
        addTool(tools, "github_list_directory", "Lista arquivos e pastas de um diretório do repositório.",
                schema(new String[]{"repository"}, new String[]{"repository","path","ref"},
                        new String[]{"repository","path"}));
        addTool(tools, "github_read_file", "Lê o conteúdo integral de um arquivo de texto do repositório.",
                schema(new String[]{"repository","path"}, new String[]{"repository","path","ref"},
                        new String[]{"repository","path"}));
        addTool(tools, "github_search_code", "Pesquisa código em um repositório. Pode exigir permissão Code: Read no token.",
                schema(new String[]{"repository","query"}, new String[]{"repository","query"},
                        new String[]{"repository","query"}));
        addTool(tools, "github_list_branches", "Lista as branches do repositório.",
                schema(new String[]{"repository"}, new String[]{"repository"}, new String[]{"repository"}));
        addTool(tools, "github_list_commits", "Lista commits recentes de uma branch ou do branch padrão.",
                schema(new String[]{"repository"}, new String[]{"repository","branch"},
                        new String[]{"repository"}));
        addTool(tools, "github_list_issues", "Lista issues do repositório, incluindo estado e título.",
                schema(new String[]{"repository"}, new String[]{"repository","state"},
                        new String[]{"repository"}));
        addTool(tools, "github_list_pull_requests", "Lista pull requests do repositório.",
                schema(new String[]{"repository"}, new String[]{"repository","state"},
                        new String[]{"repository"}));
        addTool(tools, "github_read_issue", "Lê título, descrição, estado e metadados de uma issue.",
                schema(new String[]{"repository","issue_number"}, new String[]{"repository","issue_number"},
                        new String[]{"repository","issue_number"}));
        addTool(tools, "github_read_pull_request", "Lê detalhes, descrição e branches de um pull request.",
                schema(new String[]{"repository","pull_number"}, new String[]{"repository","pull_number"},
                        new String[]{"repository","pull_number"}));
        addTool(tools, "github_read_commit", "Lê detalhes de um commit e os arquivos alterados.",
                schema(new String[]{"repository","ref"}, new String[]{"repository","ref"},
                        new String[]{"repository","ref"}));
        addTool(tools, "github_create_branch", "Cria uma branch a partir de outra branch ou referência. Pede confirmação.",
                schema(new String[]{"repository","branch_name","from_ref"},
                        new String[]{"repository","branch_name","from_ref"},
                        new String[]{"repository","branch_name","from_ref"}));
        addTool(tools, "github_list_workflow_runs", "Consulta execuções recentes do GitHub Actions.",
                schema(new String[]{"repository"}, new String[]{"repository","branch"},
                        new String[]{"repository"}));
        addTool(tools, "github_create_issue", "Cria uma issue. Sempre pede confirmação antes de gravar.",
                schema(new String[]{"repository","title"}, new String[]{"repository","title","body"},
                        new String[]{"repository","title"}));
        addTool(tools, "github_create_file", "Cria um arquivo novo no repositório. Não sobrescreve arquivos existentes. Pede confirmação.",
                schema(new String[]{"repository","path","content","message"},
                        new String[]{"repository","path","content","message","branch"},
                        new String[]{"repository","path","content","message"}));
        addTool(tools, "github_update_file", "Atualiza o conteúdo de um arquivo existente. Pede confirmação e usa o SHA atual para evitar sobrescrever mudanças concorrentes.",
                schema(new String[]{"repository","path","content","message"},
                        new String[]{"repository","path","content","message","branch"},
                        new String[]{"repository","path","content","message"}));
        addTool(tools, "github_create_pull_request", "Abre um pull request entre duas branches. Pede confirmação.",
                schema(new String[]{"repository","title","head","base"},
                        new String[]{"repository","title","head","base","body"},
                        new String[]{"repository","title","head","base"}));
        addTool(tools, "github_add_issue_comment", "Adiciona comentário a uma issue ou conversa de pull request. Pede confirmação.",
                schema(new String[]{"repository","issue_number","body"},
                        new String[]{"repository","issue_number","body"},
                        new String[]{"repository","issue_number","body"}));
        addTool(tools, "github_rerun_failed_workflow", "Reexecuta jobs com falha de uma execução do Actions. Pede confirmação.",
                schema(new String[]{"repository","run_id"},
                        new String[]{"repository","run_id"},
                        new String[]{"repository","run_id"}));
        return tools;
    }

    private static JSONObject schema(String[] required, String[] strings, String[] requiredCopy)
            throws Exception {
        JSONObject properties = new JSONObject();
        for (String name : strings) {
            if ("issue_number".equals(name) || "run_id".equals(name)) {
                properties.put(name, new JSONObject().put("type", "integer"));
            } else {
                String description = "repository".equals(name) ? "Repositório no formato dono/nome."
                        : "Valor de " + name + ".";
                properties.put(name, new JSONObject().put("type", "string").put("description", description));
            }
        }
        JSONArray req = new JSONArray();
        for (String name : requiredCopy) req.put(name);
        return new JSONObject().put("type", "object").put("properties", properties)
                .put("required", req).put("additionalProperties", false);
    }

    private static void addTool(JSONArray target, String name, String description, JSONObject parameters)
            throws Exception {
        JSONObject function = new JSONObject().put("name", name)
                .put("description", description).put("parameters", parameters);
        target.put(new JSONObject().put("type", "function").put("function", function));
    }

    public static String execute(String token, String name, JSONObject args, Confirmation confirmation)
            throws Exception {
        if (token == null || token.trim().isEmpty()) throw new Exception("Conecte o GitHub antes de usar ferramentas.");
        String repo = args.optString("repository", "").trim();
        if (!"github_list_repositories".equals(name)) validateRepository(repo);

        switch (name) {
            case "github_list_repositories":
                return listRepositories(token);
            case "github_list_directory":
                return listDirectory(token, repo, args.optString("path", ""), args.optString("ref", ""));
            case "github_read_file":
                return readFile(token, repo, args.optString("path", ""), args.optString("ref", ""));
            case "github_search_code":
                return searchCode(token, repo, args.optString("query", ""));
            case "github_list_branches":
                return getList(token, "/repos/" + repo + "/branches?per_page=50", "branches");
            case "github_list_commits":
                return getList(token, "/repos/" + repo + "/commits?per_page=20"
                        + query("sha", args.optString("branch", "")), "commits");
            case "github_list_issues":
                return getList(token, "/repos/" + repo + "/issues?per_page=30&state="
                        + safeState(args.optString("state", "open")), "issues");
            case "github_list_pull_requests":
                return getList(token, "/repos/" + repo + "/pulls?per_page=30&state="
                        + safeState(args.optString("state", "open")), "pull requests");
            case "github_read_issue":
                return readIssue(token, repo, args.optInt("issue_number", 0));
            case "github_read_pull_request":
                return readPullRequest(token, repo, args.optInt("pull_number", 0));
            case "github_read_commit":
                return readCommit(token, repo, args.optString("ref", ""));
            case "github_create_branch":
                return createBranch(token, repo, args, confirmation);
            case "github_list_workflow_runs":
                return getList(token, "/repos/" + repo + "/actions/runs?per_page=20"
                        + query("branch", args.optString("branch", "")), "workflow runs");
            case "github_create_issue":
                return createIssue(token, repo, args, confirmation);
            case "github_create_file":
                return writeFile(token, repo, args, confirmation, false);
            case "github_update_file":
                return writeFile(token, repo, args, confirmation, true);
            case "github_create_pull_request":
                return createPullRequest(token, repo, args, confirmation);
            case "github_add_issue_comment":
                return addComment(token, repo, args, confirmation);
            case "github_rerun_failed_workflow":
                return rerunWorkflow(token, repo, args, confirmation);
            default:
                throw new Exception("Ferramenta GitHub não permitida: " + name);
        }
    }

    private static String listRepositories(String token) throws Exception {
        Response r = request("GET", API + "/user/repos?per_page=50&sort=updated&direction=desc",
                token, null);
        JSONArray array = new JSONArray(r.body);
        JSONArray out = new JSONArray();
        for (int i=0; i<array.length(); i++) {
            JSONObject x=array.optJSONObject(i);
            if (x == null) continue;
            out.put(new JSONObject().put("repository",x.optString("full_name"))
                    .put("private",x.optBoolean("private"))
                    .put("default_branch",x.optString("default_branch"))
                    .put("permissions",x.optJSONObject("permissions")));
        }
        return out.toString();
    }

    private static String listDirectory(String token, String repo, String path, String ref) throws Exception {
        String clean=cleanPath(path);
        String url=API + "/repos/" + repo + "/contents" + (clean.isEmpty() ? "" : "/" + encodePath(clean))
                + (ref.isEmpty() ? "" : "?ref=" + enc(ref));
        Response r=request("GET",url,token,null);
        Object parsed=new org.json.JSONTokener(r.body).nextValue();
        if (!(parsed instanceof JSONArray)) throw new Exception("O caminho não é uma pasta. Tente github_read_file.");
        JSONArray entries=(JSONArray)parsed, out=new JSONArray();
        for(int i=0;i<entries.length();i++){
            JSONObject x=entries.optJSONObject(i); if(x==null) continue;
            out.put(new JSONObject().put("name",x.optString("name")).put("type",x.optString("type"))
                    .put("path",x.optString("path")).put("size",x.optLong("size"))
                    .put("html_url",x.optString("html_url")));
        }
        return out.toString();
    }

    private static String readFile(String token, String repo, String path, String ref) throws Exception {
        String clean=cleanPath(path);
        if(clean.isEmpty()) throw new Exception("Informe o caminho do arquivo.");
        String url=API + "/repos/" + repo + "/contents/" + encodePath(clean)
                + (ref.isEmpty() ? "" : "?ref=" + enc(ref));
        Response r=request("GET",url,token,null);
        JSONObject file=new JSONObject(r.body);
        String encoding=file.optString("encoding","");
        if(!"base64".equalsIgnoreCase(encoding)) {
            String download=file.optString("download_url","");
            if(download.isEmpty()) throw new Exception("GitHub não retornou o conteúdo base64.");
            Response raw=requestRawContent(url,token);
            return clip(raw.body,30000);
        }
        String data=file.optString("content","").replaceAll("\\s","");
        byte[] decoded=Base64.decode(data,Base64.DEFAULT);
        String body=new String(decoded,StandardCharsets.UTF_8);
        if(body.indexOf('\u0000')>=0) throw new Exception("Esse arquivo parece binário e não pode ser exibido como texto.");
        return "Arquivo: " + file.optString("path") + "\nSHA: " + file.optString("sha")
                + "\n\n" + clip(body,30000);
    }

    private static String searchCode(String token, String repo, String query) throws Exception {
        if(query.trim().isEmpty()) throw new Exception("Informe o que deseja pesquisar no código.");
        String q=query.trim()+" repo:"+repo;
        Response r=request("GET",API+"/search/code?q="+enc(q)+"&per_page=20",token,null);
        JSONObject json=new JSONObject(r.body);
        JSONArray items=json.optJSONArray("items"), out=new JSONArray();
        if(items!=null) for(int i=0;i<items.length();i++){
            JSONObject x=items.optJSONObject(i); if(x==null)continue;
            out.put(new JSONObject().put("name",x.optString("name"))
                    .put("path",x.optString("path")).put("html_url",x.optString("html_url"))
                    .put("repository",x.optJSONObject("repository")==null?repo:x.optJSONObject("repository").optString("full_name")));
        }
        return out.toString();
    }

    private static String getList(String token,String path,String label)throws Exception{
        Response r=request("GET",API+path,token,null);
        Object parsed=new org.json.JSONTokener(r.body).nextValue();
        JSONArray array=parsed instanceof JSONArray?(JSONArray)parsed:
                parsed instanceof JSONObject?((JSONObject)parsed).optJSONArray("workflow_runs"):null;
        if(array==null) return r.body;
        JSONArray out=new JSONArray();
        for(int i=0;i<array.length();i++){
            JSONObject x=array.optJSONObject(i); if(x==null)continue;
            JSONObject slim=new JSONObject();
            String[] fields={"name","full_name","title","number","state","html_url","sha","message",
                    "created_at","updated_at","conclusion","status","head_branch","base_branch","id"};
            for(String f:fields) if(x.has(f)) slim.put(f,x.opt(f));
            if(x.has("commit")&&x.optJSONObject("commit")!=null)
                slim.put("commit_message",x.optJSONObject("commit").optJSONObject("message") == null
                        ? x.optJSONObject("commit").optString("message")
                        : x.optJSONObject("commit").optJSONObject("message").optString("message"));
            out.put(slim);
        }
        return label+": "+out.toString();
    }

    private static String readIssue(String token,String repo,int number)throws Exception{
        if(number<=0)throw new Exception("Número de issue inválido.");
        Response r=request("GET",API+"/repos/"+repo+"/issues/"+number,token,null);
        JSONObject x=new JSONObject(r.body);
        return new JSONObject().put("number",number).put("title",x.optString("title"))
                .put("state",x.optString("state")).put("body",clip(x.optString("body",""),18000))
                .put("html_url",x.optString("html_url")).put("comments",x.optInt("comments"))
                .put("labels",x.optJSONArray("labels")).toString();
    }

    private static String readPullRequest(String token,String repo,int number)throws Exception{
        if(number<=0)throw new Exception("Número de pull request inválido.");
        Response r=request("GET",API+"/repos/"+repo+"/pulls/"+number,token,null);
        JSONObject x=new JSONObject(r.body);
        JSONObject head=x.optJSONObject("head"), base=x.optJSONObject("base");
        return new JSONObject().put("number",number).put("title",x.optString("title"))
                .put("state",x.optString("state")).put("body",clip(x.optString("body",""),18000))
                .put("html_url",x.optString("html_url")).put("merged",x.optBoolean("merged"))
                .put("head",head==null?"":head.optString("ref"))
                .put("base",base==null?"":base.optString("ref"))
                .put("mergeable",x.opt("mergeable")).toString();
    }

    private static String readCommit(String token,String repo,String ref)throws Exception{
        if(ref==null||ref.trim().isEmpty())throw new Exception("Informe SHA ou referência do commit.");
        Response r=request("GET",API+"/repos/"+repo+"/commits/"+enc(ref.trim()),token,null);
        JSONObject x=new JSONObject(r.body);
        JSONObject commit=x.optJSONObject("commit"), message=commit==null?null:commit.optJSONObject("message");
        String fullMessage=commit==null?"":commit.optString("message","");
        JSONArray files=x.optJSONArray("files"), out=new JSONArray();
        if(files!=null)for(int i=0;i<files.length()&&i<40;i++){
            JSONObject f=files.optJSONObject(i); if(f==null)continue;
            out.put(new JSONObject().put("filename",f.optString("filename"))
                    .put("status",f.optString("status")).put("additions",f.optInt("additions"))
                    .put("deletions",f.optInt("deletions")).put("patch",clip(f.optString("patch",""),1200)));
        }
        return new JSONObject().put("sha",x.optString("sha"))
                .put("message",fullMessage).put("html_url",x.optString("html_url"))
                .put("files",out).toString();
    }

    private static String createBranch(String token,String repo,JSONObject args,Confirmation confirmation)throws Exception{
        String name=required(args,"branch_name"), from=required(args,"from_ref");
        if(!isSafeBranchName(name))throw new Exception("Nome de branch inválido.");
        Response source=request("GET",API+"/repos/"+repo+"/git/ref/heads/"+encodePath(from),token,null);
        String sha=new JSONObject(source.body).optJSONObject("object").optString("sha","");
        if(sha.isEmpty())throw new Exception("Não foi possível localizar a referência de origem.");
        requireConfirmation(confirmation,"Criar branch em "+repo,
                "Nova branch: "+name+"\\nCriada a partir de: "+from+"\\nSHA inicial: "+sha);
        JSONObject payload=new JSONObject().put("ref","refs/heads/"+name).put("sha",sha);
        Response created=request("POST",API+"/repos/"+repo+"/git/refs",token,payload);
        return "Branch criada: "+new JSONObject(created.body).optString("ref",created.body);
    }

    private static String createIssue(String token,String repo,JSONObject args,Confirmation confirmation)throws Exception{
        String title=required(args,"title"), body=args.optString("body","");
        requireConfirmation(confirmation,"Criar issue em "+repo,"Título: "+title+"\n\n"+clip(body,1500));
        JSONObject payload=new JSONObject().put("title",title).put("body",body);
        Response r=request("POST",API+"/repos/"+repo+"/issues",token,payload);
        return "Issue criada: "+new JSONObject(r.body).optString("html_url",r.body);
    }

    private static String writeFile(String token,String repo,JSONObject args,Confirmation confirmation,boolean update)throws Exception{
        String path=cleanPath(required(args,"path")), content=args.optString("content","");
        if(path.isEmpty()||content.isEmpty()) throw new Exception("Caminho e conteúdo são obrigatórios.");
        if(content.length()>90000) throw new Exception("Conteúdo muito grande para uma única operação. Limite: 90 mil caracteres.");
        String branch=args.optString("branch","");
        String writeUrl=API+"/repos/"+repo+"/contents/"+encodePath(path);
        String lookupUrl=writeUrl+(branch.isEmpty()?"":"?ref="+enc(branch));
        Response existing=requestAllowNotFound("GET",lookupUrl,token,null);
        String sha=existing.status==200?new JSONObject(existing.body).optString("sha",""):"";
        if(update && sha.isEmpty()) throw new Exception("Arquivo não encontrado. Use github_create_file para criar.");
        if(!update && !sha.isEmpty()) throw new Exception("O arquivo já existe. A IA não irá sobrescrever; use github_update_file.");
        if(update && sha.isEmpty()) throw new Exception("Não foi possível obter o SHA do arquivo.");
        String verb=update?"Atualizar":"Criar";
        String detail=verb+" arquivo "+path+" em "+repo+"\nBranch: "+(branch.isEmpty()?"padrão":branch)
                +"\nCaracteres: "+content.length()+"\n\nPrévia:\n"+clip(content,1800);
        requireConfirmation(confirmation,verb+" arquivo no GitHub",detail);
        JSONObject payload=new JSONObject().put("message",required(args,"message"))
                .put("content",Base64.encodeToString(content.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));
        if(!branch.isEmpty())payload.put("branch",branch);
        if(update)payload.put("sha",sha);
        Response r=request("PUT",writeUrl,token,payload);
        JSONObject json=new JSONObject(r.body);
        JSONObject savedContent = json.optJSONObject("content");
        String html = savedContent == null ? "" : savedContent.optString("html_url", "");
        return verb+" concluído: "+(html.isEmpty()?r.body:html);
    }

    private static String createPullRequest(String token,String repo,JSONObject args,Confirmation confirmation)throws Exception{
        String title=required(args,"title"), head=required(args,"head"), base=required(args,"base");
        String body=args.optString("body","");
        requireConfirmation(confirmation,"Criar pull request em "+repo,
                title+"\n"+head+" → "+base+"\n\n"+clip(body,1200));
        JSONObject payload=new JSONObject().put("title",title).put("head",head).put("base",base).put("body",body);
        Response r=request("POST",API+"/repos/"+repo+"/pulls",token,payload);
        return "Pull request criado: "+new JSONObject(r.body).optString("html_url",r.body);
    }

    private static String addComment(String token,String repo,JSONObject args,Confirmation confirmation)throws Exception{
        int number=args.optInt("issue_number",0);
        String body=required(args,"body");
        if(number<=0)throw new Exception("Número de issue ou pull request inválido.");
        requireConfirmation(confirmation,"Adicionar comentário em "+repo+" #"+number,clip(body,2000));
        Response r=request("POST",API+"/repos/"+repo+"/issues/"+number+"/comments",
                token,new JSONObject().put("body",body));
        return "Comentário publicado: "+new JSONObject(r.body).optString("html_url",r.body);
    }

    private static String rerunWorkflow(String token,String repo,JSONObject args,Confirmation confirmation)throws Exception{
        long id=args.optLong("run_id",0);
        if(id<=0)throw new Exception("ID de execução inválido.");
        requireConfirmation(confirmation,"Reexecutar GitHub Actions",
                "Reexecutar jobs que falharam na execução "+id+" de "+repo+".");
        Response r=request("POST",API+"/repos/"+repo+"/actions/runs/"+id+"/rerun-failed-jobs",token,new JSONObject());
        return "Solicitação de reexecução enviada. HTTP "+r.status+".";
    }

    private static void requireConfirmation(Confirmation confirmation,String action,String details)throws Exception{
        if(confirmation==null||!confirmation.confirm(action,details))
            throw new Exception("Ação cancelada pelo usuário; nenhuma alteração foi feita.");
    }

    private static String required(JSONObject args,String key)throws Exception{
        String value=args.optString(key,"").trim();
        if(value.isEmpty())throw new Exception("Parâmetro obrigatório ausente: "+key);
        return value;
    }

    public static boolean isSafeBranchName(String name){
        if(name==null||name.trim().isEmpty()||name.startsWith("/")||name.endsWith("/")
                ||name.endsWith(".lock")||name.contains("..")||name.contains("@{")
                ||name.contains("//")||name.contains("\\\\")||name.indexOf(' ')>=0)return false;
        return name.matches("[A-Za-z0-9._/-]+");
    }

    public static boolean isSafeRepository(String repo){
        return repo!=null && repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
                && !repo.contains("..");
    }

    public static boolean isSafePath(String path){
        if(path==null)return false;
        String p=path.trim();
        if(p.startsWith("/")||p.contains("\\")||p.indexOf('\u0000')>=0)return false;
        for(String part:p.split("/")) if("..".equals(part)||".".equals(part)) return false;
        return true;
    }

    private static void validateRepository(String repo)throws Exception{
        if(!isSafeRepository(repo))throw new Exception("Repositório inválido. Use dono/nome.");
    }
    private static String cleanPath(String path)throws Exception{
        String p=path==null?"":path.trim();
        if(!isSafePath(p))throw new Exception("Caminho inválido ou tentativa de sair do repositório.");
        return p;
    }
    private static String encodePath(String path)throws Exception{
        String[] parts=path.split("/");
        StringBuilder out=new StringBuilder();
        for(String part:parts){if(out.length()>0)out.append('/');out.append(enc(part));}
        return out.toString();
    }
    private static String enc(String value)throws Exception{
        return URLEncoder.encode(value,StandardCharsets.UTF_8.name()).replace("+","%20");
    }
    private static String query(String key,String value)throws Exception{
        return value==null||value.trim().isEmpty()?"":"&"+key+"="+enc(value.trim());
    }
    private static String safeState(String state){
        return "closed".equalsIgnoreCase(state)?"closed":"all".equalsIgnoreCase(state)?"all":"open";
    }
    private static String clip(String value,int max){
        if(value==null)return "";
        return value.length()<=max?value:value.substring(0,max)+"\n[conteúdo cortado]";
    }

    private static Response requestRaw(String address)throws Exception{
        if(address==null || !address.startsWith("https://raw.githubusercontent.com/")
                || address.contains("@")) throw new Exception("Endereço de download do arquivo não permitido.");
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setRequestMethod("GET"); c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setRequestProperty("Accept","text/plain, application/octet-stream");
        try{
            int code=c.getResponseCode();
            InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            String raw=stream==null?"":readLimited(stream,LIMIT);
            if(code<200||code>=300)throw new Exception("Download do conteúdo falhou com HTTP "+code+".");
            return new Response(code,raw);
        }finally{c.disconnect();}
    }

    private static Response requestRawContent(String address,String token)throws Exception{
        if(address==null || !address.startsWith(API+"/repos/"))
            throw new Exception("Endereço GitHub para leitura não permitido.");
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setRequestMethod("GET"); c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setRequestProperty("Accept","application/vnd.github.raw+json");
        c.setRequestProperty("Authorization","Bearer "+token);
        c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        try{
            int code=c.getResponseCode();
            InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            String raw=stream==null?"":readLimited(stream,LIMIT);
            if(code<200||code>=300)throw new Exception("Leitura do arquivo falhou com HTTP "+code+".");
            return new Response(code,raw);
        }finally{c.disconnect();}
    }

    private static Response requestAllowNotFound(String method,String address,String token,JSONObject body)throws Exception{
        return requestInternal(method,address,token,body,true);
    }
    private static Response request(String method,String address,String token,JSONObject body)throws Exception{
        return requestInternal(method,address,token,body,false);
    }
    private static Response requestInternal(String method,String address,String token,JSONObject body,boolean allowNotFound)throws Exception{
        if(!address.startsWith(API+"/"))throw new Exception("Destino GitHub não permitido.");
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setRequestMethod(method); c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setRequestProperty("Accept","application/vnd.github+json");
        c.setRequestProperty("Authorization","Bearer "+token);
        c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        if(body!=null){
            c.setDoOutput(true); c.setRequestProperty("Content-Type","application/json; charset=utf-8");
            byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream out=c.getOutputStream()){out.write(bytes);}
        }
        try{
            int code=c.getResponseCode();
            InputStream stream=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            String raw=stream==null?"":readLimited(stream,LIMIT);
            if(allowNotFound&&code==404)return new Response(code,raw);
            if(code<200||code>=300){
                String msg=raw;
                try{msg=new JSONObject(raw).optString("message",raw);}catch(Exception ignored){}
                throw new HttpError(code,"GitHub HTTP "+code+": "+msg);
            }
            return new Response(code,raw);
        }finally{c.disconnect();}
    }
    private static String readLimited(InputStream in,int max)throws Exception{
        try(InputStream input=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n,total=0;
            while((n=input.read(b))!=-1){total+=n;if(total>max)throw new Exception("Resposta GitHub excedeu 1 MB.");out.write(b,0,n);}
            return out.toString("UTF-8");
        }
    }
    private static final class Response{
        final int status; final String body;
        Response(int status,String body){this.status=status;this.body=body;}
    }
    private static final class HttpError extends Exception{
        HttpError(int status,String message){super(message);}
    }
}
