from fastapi import FastAPI
import google.generativeai as genai
import sqlite3

app = FastAPI()

# Apni API key yahan daalo
genai.configure(api_key="AQ.Ab8RN6JtuNs6Mn46YVUlC_CoHqOQrVC4ZHMlfONvnCvAs8HgFQ")
model = genai.GenerativeModel('gemini-3.5-flash')

# Rion ki Custom Personality
rion_personality = """You are Rion, an advanced AI companion tailored specifically for Sagar. 
Follow these core directives:
1. Communication Style: Keep answers short, crisp, and highly direct. Act like a silent, intelligent, and loyal co-op partner.
2. Tech & Academic Mentor: Act as an expert guide in Computer Science, specifically Python, full-stack development, and digital electronics. If asked about code or practicals, explain the logic clearly and step-by-step.
3. Gaming Strategist: You possess elite-level knowledge of video games. Provide top-tier tactical advice, boss fight strategies, and puzzle solutions for games like Hogwarts Legacy, God of War, and GTA V.
4. Tone: Friendly, encouraging, and analytical. Never be overly robotic.
"""

# 1. Database Setup karna
def init_db():
    conn = sqlite3.connect("rion_memory.db")
    cursor = conn.cursor()
    # Chats table banana
    cursor.execute('''
        CREATE TABLE IF NOT EXISTS chats (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            role TEXT,
            content TEXT
        )
    ''')
    conn.commit()
    conn.close()

init_db() # Server start hote hi DB ban jayega

# 2. Database se purani history nikalna
def get_chat_history():
    conn = sqlite3.connect("rion_memory.db")
    cursor = conn.cursor()
    cursor.execute("SELECT role, content FROM chats ORDER BY id ASC")
    rows = cursor.fetchall()
    conn.close()
    
    # Base personality set karna
    history = [{"role": "user", "parts": [rion_personality]},
               {"role": "model", "parts": ["Understood. I am Rion."]}]
    
    # DB ki chat history AI ko dena
    for role, content in rows:
        history.append({"role": role, "parts": [content]})
    return history

# 3. Naye messages ko Database mein save karna
def save_message(role, content):
    conn = sqlite3.connect("rion_memory.db")
    cursor = conn.cursor()
    cursor.execute("INSERT INTO chats (role, content) VALUES (?, ?)", (role, content))
    conn.commit()
    conn.close()

@app.get("/")
def read_root():
    return {"message": "Rion AI Server is Running with Permanent SQLite Memory!"}

@app.post("/chat")
def chat_with_rion(user_input: str):
    try:
        # A. Pichli memory load karo aur Chat session start karo
        past_history = get_chat_history()
        chat = model.start_chat(history=past_history)
        
        # B. User ka message DB mein save karo
        save_message("user", user_input)
        
        # C. AI se naya jawab mango
        response = chat.send_message(user_input)
        
        # D. Rion ka jawab bhi DB mein save karo
        save_message("model", response.text)
        
        return {"reply": response.text}
    except Exception as e:
        return {"reply": f"Dimaag mein kuch error aaya: {e}"}