export default {
  async fetch(req, env) {
    if (req.method !== "POST" || !env.APP_TOKEN || req.headers.get("Authorization") !== `Bearer ${env.APP_TOKEN}`)
      return new Response("Unauthorized", { status: 401 });
    try {
      const { messages } = await req.json();
      const contents = messages.slice(-12).map(m => ({ role: m.mine ? "user" : "model", parts: [{ text: String(m.text).slice(0, 4000) }] }));
      while (contents[0]?.role === "model") contents.shift();
      const model = env.GEMINI_MODEL || "gemini-flash-latest";
      const r = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
        body: JSON.stringify({ systemInstruction: { parts: [{ text: "You are JARVIS, a concise, helpful assistant. Replies are spoken aloud: no markdown. You cannot control the phone; never claim you did." }] }, contents })
      });
      if (!r.ok) return new Response("AI error", { status: 502 });
      const data = await r.json();
      const reply = data.candidates?.[0]?.content?.parts?.map(p => p.text || "").join("") || "I have no answer for that.";
      return Response.json({ reply });
    } catch { return new Response("Bad request", { status: 400 }); }
  }
};
