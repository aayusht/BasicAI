package com.aayush.simpleai.llm

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put


/**
 * Manages a collection of tools and provides methods to execute tools and get their specifications.
 *
 * @property tools A list of [JsonTool].
 */
class ToolManager(val tools: List<JsonTool> = emptyList()) {

    val internalTools: Map<String, JsonTool> = tools.associateBy { it.name }

    /**
     * Executes a tool function by its name with the given parameters.
     *
     * @param functionName The name of the tool function to execute.
     * @param params A JsonObject containing the parameter names and their values.
     * @return The result of the tool function execution as a string.
     * @throws IllegalArgumentException if the tool function is not found.
     */
    suspend fun execute(functionName: String, params: JsonObject): JsonElement {
        try {
            val tool =
                internalTools[functionName]
                    ?: throw IllegalArgumentException("Tool not found: $functionName")
            return Json.parseToJsonElement(tool.execute(params))
        } catch (e: Exception) {
            return JsonPrimitive("Error occured. $e")
        }
    }

    /**
     * Gets the tools description for all registered tools in Open API format.
     *
     * @return A json array of OpenAPI tool description JSON as string.
     */
    fun getToolsDescription() =
        buildJsonArray {
            for (tool in internalTools.values) {
                // Wrap the Open API spec in function object, expected by the native library.
                add(
                    buildJsonObject {
                        put("type", "function")
                        put("function", tool.getToolDescription())
                    }
                )
            }
        }
}

/**
 * An abstract class for defining a tool using an Open API specification.
 *
 * This class provides a way to define a tool by providing a JSON that conforms to the Open
 * API specification. The tool can then be executed by providing a JSON containing the
 * parameters.
 */
sealed class JsonTool(
    val name: String,
    val description: String,
    val paramsJson: JsonObject,
) {

    /**
     * Gets the tool description JSON string based on the Open API specification.
     *
     * The JSON string should be a valid JSON object with keys:
     * - name : Required. The name of the tool.
     * - description: Optional. A brief description of the function.
     * - parameters: Optional. Describes the parameters to this function.
     *
     * For example,
     * - {"name":"addition","description":"Add all
     *   numbers.","parameters":{"type":"object","properties":{"numbers":{"type":"array","items":{"type":"number"}},"description":"The
     *   list of numbers to sum."},"required":["numbers"]}}
     */
    fun getToolDescription(): JsonObject = buildJsonObject {
        put("name", name)
        put("description", description)
        put("parameters", paramsJson)
    }

    /**
     * Executes the tools with the paramsJsonString and return the result as string.
     *
     * The paramsJsonString is a JSONObject where the keys are the name of the parameters.
     *
     * For examples, {"numbers":[3.0,4.5,6.0]}
     *
     * The return value is the JSON string of the results. For examples,
     * - 13.5 // return a JSON primitive value
     * - {"sum": 13.5} // return as a JSON Object
     */
    abstract suspend fun execute(params: JsonElement): String
}

class WebSearchTool : JsonTool(
    name = "webSearch",
    description = """
            Search for any needed information and receive a summary of results.
            It's possible much of the info is not relevant. Focus on the original user query, don't just summarize these results.
            Try to use website names more often than using links. If you need to provide a link, use markdown.
            """.trim(),
    paramsJson = Json.parseToJsonElement("""
        {
            "type": "object",
            "properties": {
                "query": {
                    "type": "string",
                    "description": "Information you would like to query the web for."
                }
            },
            "required": ["query"]
        }
    """.trimIndent()).jsonObject
) {
    override suspend fun execute(params: JsonElement): String {
        return webSearch(params.jsonObject.getValue("query").toString())
    }
}