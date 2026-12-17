/*
 * Copyright (c) 2002-2025, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.service.task;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.service.FormResponseService;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfig;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.plugins.workflowcore.service.config.ITaskConfigService;
import fr.paris.lutece.plugins.workflowcore.service.task.SimpleTask;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.portal.service.i18n.I18nService;

/**
 * This class is a task to edit a form response
 *
 */
@Dependent
@Named( "workflow-forms.editFormResponseAutoUpdateTask" )
public class EditFormResponseAutoUpdateTask extends SimpleTask
{
    private final IFormsTaskService _formsTaskService;

    @Inject
    private IEditFormResponseTaskService _editFormResponseTaskService;

    @Inject
    @Named( "workflow-forms.editFormResponseConfigService" )
    private ITaskConfigService _taskEditFormConfigService;

    @Inject
    private FormResponseService _formResponseService;

    // Message
    private static final String MESSAGE_TASK_TITLE = "module.workflow.forms.task.editFormResponseAutoUpdate.title";

    /**
     * Constructor
     * 
     * @param formsTaskService
     *            the form task service
     */
    @Inject
    public EditFormResponseAutoUpdateTask( IFormsTaskService formsTaskService )
    {
        _formsTaskService = formsTaskService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getTitle( Locale local )
    {
        return I18nService.getLocalizedString( MESSAGE_TASK_TITLE, local );
    }

    @Override
    public void processTask( int nIdResourceHistory, HttpServletRequest request, Locale locale )
    {
        EditFormResponseConfig config = _taskEditFormConfigService.findByPrimaryKey( getId( ) );

        if ( config == null )
        {
            // a task added to an action and never configured has nothing to write: reading its configuration threw, and the whole workflow
            // action failed with it
            AppLogService.error( "Workflow forms : task {} writes nothing, it was never configured", getId( ) );

            return;
        }

        List<EditFormResponseConfigValue> configValueList = config.getListConfigValues( );
        ResourceHistory resourceHistory = _formsTaskService.findResourceHistory( nIdResourceHistory );
        
        if ( resourceHistory == null )
        {
            return;
        }
        
        FormResponse formResponse = FormResponseHome.findByPrimaryKey( resourceHistory.getIdResource( ) );
        if ( formResponse == null )
        {
            return;
        }
        
        List<FormQuestionResponse> listFormQuestionResponse = FormQuestionResponseHome
                .getFormQuestionResponseListByFormResponse( formResponse.getId( ) );
        List<FormQuestionResponse> listFormQuestionResponseToSave = new ArrayList<>( );
        for ( EditFormResponseConfigValue configValue : configValueList )
        {
            FormQuestionResponse questionResponse = prepareQuestionResponse( configValue, config.isMultiform( ), formResponse, listFormQuestionResponse );
            if ( questionResponse != null )
            {
                listFormQuestionResponseToSave.add( questionResponse );
            }
        }
        _editFormResponseTaskService.saveResponses( formResponse, listFormQuestionResponseToSave );
        _formResponseService.saveFormResponse( formResponse );
    }

    /**
     * Prepares the question response a configured value writes on the form response.
     *
     * A value it cannot write is skipped, logged when it is a configuration error, and the action goes on with the other values: a mono-form value
     * configured on another form (a workflow may serve several forms), a question removed since, a form carrying no question for the code in
     * multiform, a question whose entry is gone, a value none of the choices of the question carries.
     *
     * @param configValue
     *            the configured value
     * @param bMultiform
     *            true if the configuration designates its questions by code
     * @param formResponse
     *            the form response being processed
     * @param listFormQuestionResponse
     *            all the question responses of the form response
     * @return the question response to save, or null if the value is skipped
     */
    FormQuestionResponse prepareQuestionResponse( EditFormResponseConfigValue configValue, boolean bMultiform, FormResponse formResponse,
            List<FormQuestionResponse> listFormQuestionResponse )
    {
        // a workflow may serve several forms: a value configured on a question of another form does not concern this response, and writing it gave
        // the response an answer and a step of that other form. The task letting an agent edit a response already filters this way
        if ( !bMultiform && ( configValue.getForm( ) == null || configValue.getForm( ).getId( ) != formResponse.getFormId( ) ) )
        {
            return null;
        }

        FormQuestionResponse questionResponse = findQuestionResponse( listFormQuestionResponse, configValue, bMultiform );

        if ( questionResponse == null )
        {
            Question question = findQuestion( configValue, bMultiform, formResponse.getFormId( ) );

            if ( question == null || question.getEntry( ) == null )
            {
                // in multiform the configuration names a code and holds no question at all, and in mono-form the question may have been removed:
                // reading one from it threw, and the whole workflow action failed with it
                AppLogService.error( "Workflow forms : task {} writes nothing on the response {}, the form {} carries no question for {}", getId( ),
                        formResponse.getId( ), formResponse.getFormId( ), bMultiform ? "the code " + configValue.getCode( ) : "this configuration" );

                return null;
            }

            questionResponse = new FormQuestionResponse( );
            Response response = new Response( );
            response.setEntry( question.getEntry( ) );
            questionResponse.setQuestion( question );
            questionResponse.setIdStep( question.getIdStep( ) );
            questionResponse.setEntryResponse( Arrays.asList( response ) );
            questionResponse.setIdFormResponse( formResponse.getId( ) );
        }
        if ( questionResponse.getQuestion( ).getEntry( ) == null )
        {
            // a question whose entry is gone cannot be written on: reading its fields threw, and the whole action failed
            AppLogService.error( "Workflow forms : task {} writes nothing on the response {}, the question {} has no entry any more", getId( ),
                    formResponse.getId( ), questionResponse.getQuestion( ).getId( ) );

            return null;
        }
        if ( !setAnswer( questionResponse, configValue.getResponse( ) ) )
        {
            // the value was written even when no choice of this question carried it, giving a response that names an answer the form does not
            // offer. Multiform makes it reachable: the forms carrying one code need not offer the same choices
            AppLogService.error( "Workflow forms : task {} writes nothing on the response {}, the question {} offers no answer valued {}", getId( ),
                    formResponse.getId( ), questionResponse.getQuestion( ).getId( ), configValue.getResponse( ) );

            return null;
        }

        return questionResponse;
    }

    /**
     * The question a configured value designates for a response with no answer for it yet. In multiform the configuration names a technical code and
     * keeps no question: several forms carry that code, so the one that answers is the question of the form the response was filled on, the way the
     * task that lets an agent edit a response resolves it.
     *
     * @param configValue
     *            the configured value
     * @param bMultiform
     *            true if the configuration designates its questions by code
     * @param nIdForm
     *            the form of the response
     * @return the question, or null when the form carries none (or the question was removed)
     */
    private static Question findQuestion( EditFormResponseConfigValue configValue, boolean bMultiform, int nIdForm )
    {
        if ( !bMultiform )
        {
            return configValue.getQuestion( );
        }

        for ( Question question : QuestionHome.findByCode( configValue.getCode( ) ) )
        {
            Step step = StepHome.findByPrimaryKey( question.getIdStep( ) );

            // a question left behind by a removed step belongs to no form
            if ( step != null && step.getIdForm( ) == nIdForm )
            {
                return question;
            }
        }

        return null;
    }

    /**
     * Writes the configured value on the response, and the choice carrying it when the question offers choices. A question without a choice holds
     * free text, which the configuration screen lets an administrator type: such a value is written as it is. A question with choices only accepts
     * one of them, otherwise the response would name an answer the form does not offer.
     *
     * @param questionResponse
     *            the question response to write on
     * @param strValue
     *            the configured value
     * @return false when the question has choices and none of them carries this value
     */
    static boolean setAnswer( FormQuestionResponse questionResponse, String strValue )
    {
        List<Field> listChoice = questionResponse.getQuestion( ).getEntry( ).getFields( ) == null ? new ArrayList<>( )
                : questionResponse.getQuestion( ).getEntry( ).getFields( ).stream( )
                        .filter( field -> IEntryTypeService.FIELD_ANSWER_CHOICE.equals( field.getCode( ) ) ).collect( Collectors.toList( ) );
        Response response = questionResponse.getEntryResponse( ).get( 0 );

        if ( listChoice.isEmpty( ) )
        {
            response.setResponseValue( strValue );

            return true;
        }

        Field field = findFieldByValue( listChoice, strValue );
        if ( field == null )
        {
            return false;
        }
        response.setResponseValue( strValue );
        response.setField( field );

        return true;
    }

    /**
     * Finds, among all the question responses of the form response, the one of the question of a configured value: by question code for a multiform
     * configuration, by question id otherwise. Each configured value is searched in the whole list, whatever the values processed before.
     *
     * @param listFormQuestionResponse
     *            all the question responses of the form response
     * @param configValue
     *            the configured value
     * @param bMultiform
     *            true if the configuration applies to several forms (questions matched by code)
     * @return the question response of the question of the configured value, or null if the form response has none, or if the question was
     *         removed
     */
    static FormQuestionResponse findQuestionResponse( List<FormQuestionResponse> listFormQuestionResponse, EditFormResponseConfigValue configValue,
            boolean bMultiform )
    {
        return listFormQuestionResponse.stream( )
                .filter( fqr -> bMultiform ? fqr.getQuestion( ).getCode( ).equals( configValue.getCode( ) )
                        // a mapping whose question was removed since holds none: it matches nothing
                        : configValue.getQuestion( ) != null && fqr.getQuestion( ).getId( ) == configValue.getQuestion( ).getId( ) )
                .findFirst( ).orElse( null );
    }

    /**
     * Finds the field of an entry whose value is the configured response. The fields of an entry may have no value (a text entry has configuration
     * fields without value), they never match.
     *
     * @param listFields
     *            the fields of the entry
     * @param strValue
     *            the configured response
     * @return the last field whose value is the configured response, or null if none
     */
    static Field findFieldByValue( List<Field> listFields, String strValue )
    {
        Field fieldFound = null;
        if ( listFields != null )
        {
            for ( Field field : listFields )
            {
                if ( field.getValue( ) != null && field.getValue( ).equals( strValue ) )
                {
                    fieldFound = field;
                }
            }
        }
        return fieldFound;
    }
}
