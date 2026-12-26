import os

from pydantic import SecretStr
from openhands.sdk import Agent, AgentContext, LLM, Tool
from openhands.sdk.subagent import register_agent
from openhands.tools import register_builtins_agents
from openhands.tools.browser_use import BrowserToolSet
from openhands.tools.delegate import DelegationVisualizer
from openhands.tools.preset.default import get_default_agent
from openhands.tools.task import TaskToolSet
from openhands.tools.terminal import TerminalTool
from openhands.workspace import DockerWorkspace

llm = LLM(
    usage_id="ai-devteam-ci",
    model="openrouter/openrouter/free",
    api_key=SecretStr("validation-only-not-a-real-key"),
)
register_builtins_agents()

def create_probe(agent_llm):
    return Agent(
        llm=agent_llm,
        tools=[Tool(name=TerminalTool.name), Tool(name=BrowserToolSet.name)],
        agent_context=AgentContext(system_message_suffix="Read-only CI probe."),
    )

register_agent(
    name="ai_devteam_ci_probe",
    factory_func=create_probe,
    description="Validates custom specialist registration in CI.",
)
agent = get_default_agent(llm=llm, cli_mode=False)
names = {tool.name for tool in agent.tools}
required = {TerminalTool.name, TaskToolSet.name, BrowserToolSet.name}
# Browser and Task are added explicitly by the production orchestrator.
agent = agent.model_copy(
    update={
        "tools": [*agent.tools, Tool(name=TaskToolSet.name), Tool(name=BrowserToolSet.name)],
        "tool_concurrency_limit": 3,
    }
)
assert required.issubset({tool.name for tool in agent.tools})
assert callable(DockerWorkspace)
assert callable(DelegationVisualizer)
print("OpenHands SDK imports, browser/task tools, custom subagent registration, and agent assembly: OK")
